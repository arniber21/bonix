# Programming Assignment 4 - IR Generation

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

We added IR generation (to the given IR), IR lowering (to a canonical form of the given IR), and
basic-block reorganizing. Together with the given IR
interpreter, this allows us to run Eta programs for the first time (super cool). To enable IR
generation, we had to rename variables ($\alpha$-renaming). We had to refactor the Typed AST with
extra information from the original AST and extra context while type-checking to enable these
changes. Since we have two forms of constant folding (AST and IR), we had to add extra bookkeeping
to reconcile the AST constant folding with the data section. Because

## Specification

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
- We run the IR Generator, which:
    - First, $\alpha$-rename the Typed AST (explained further below)
    - Then, generate mid-level IR (`IRGenerator`)
    - Then, lower that mid-level IR (`IRLowerer`)
    - Optionally, run the following optimizations:
        - Constant-folding (IR-level)

#### $\alpha$-Renaming

We include a Typed AST compiler pass that assigns globally unique names to every variable in the
typed AST (e.g., x becomes `x$0`, `x$1`) This eliminates the possibility of name collisions caused
by variable shadowing, where two distinct variables share the same source name in nested scopes,
which would otherwise produce conflicting IRTemp nodes during IR generation. The pass runs on the
TypedProgram immediately before lowering to IR, so that the IR generator can use each variable's
name directly as a flat temporary without needing to track lexical scopes. We combine this pass with
ABI renaming, so it is quite convenient.

We also have to perform further renaming when importing and resolving modules during interpretation,
because if names conflict, it would be pretty bad. To solve this, we prefix different program
symbols with a "namespace" (the name of the program) so that they are unique (with the exception of
the main method, of which there can only be one).

#### Data Section Tagging

We store all 1D array literals and strings in the data-section of our IR, as required by the
specification. Because we implement constant folding at the AST level, that means that we have to
have extra logic to ensure that when folding together arrays and strings, we store them in the data
section properly. To handle 2D array literals, we store the nested 1D array literals in the data
section and have the 2D array make references to those arrays in the code (which $\alpha$-renaming
makes quite robust). Because of this, we consolidated the logic into the constructor for Typed AST
nodes, with an auxiliary data structure for keeping track of it `LiteralRegistry`. This makes it
so that the translations have no extra code. We did have to thread through the program into the
type checker so that the constants were added to the program, but this was a nice change that
enabled other parts of the assignment as well.

##### Fixing Type Checker Inconsistencies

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

#### Literal Registry

The IR requires that all string and array constants be declared as named globals before any function
bodies reference them. Rather than discovering these constants with a post-hoc AST walk at IR
generation time, we track them incrementally from the moment they are created.

A `LiteralRegistry` is embedded directly in the `TypedProgram` record. Whenever the type checker or
constant folder constructs a `TypedStringLiteral` or `TypedArrayLiteral`, the record's constructor
registers the value with the registry. If an identical value has already been registered, the
existing ID is reused and its reference count is incremented; otherwise a fresh ID is assigned. This
gives us deduplication as a natural consequence of construction: two identical string literals
anywhere in the program share a single registry entry without requiring a separate collection pass.

The registry also handles cleanup during optimization. Our constant folding pass can create new
literals (e.g., folding `"ab" + "cd"` into a single array) and render old ones unreachable. Each
time the folder replaces a literal, it calls `release()` on the old ID, which decrements the
reference count and removes the entry entirely when it reaches zero. This keeps the registry
consistent with the AST at all times, with no need for a separate dead-literal elimination pass.

For an array literal to go in the data section, all of its elements must be
literals (int, bool, char) or other arrays that satisfy the previous condition
(strings, arrays consisting only of ints, etc.).

#### IR-Level Constant Folding

We implement constant folding at the IR level using a Visitor extended from the given `IRVisitor`
class; the semantics are
exactly equivalent to the AST-level constant folding, with the tree traversal being factored out by
the Visitor pattern.

The Visitor pattern made our IR constant folding extremely readable and easy-to-implement. We
believe that there may be value in converting the AST constant folding from its current direct
recursive implementation over to the visitor pattern in a later assignments for increased
readability and debugging potential.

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

### E2E Testing

Since we have an IR interpreter, we now have the ability to write end-to-end tests. These
comprehensively test each stage of the compiler in a very effective manner, so we began to rely
heavily on them. We've written a comprehensive suite of programs in the `src/test/examples/irtest`
folder, including both negative and positive examples. This helped us achieve ~90% line coverage on
the most essential user-implemented parts of the compiler (IR generator/lowerer, type checker,
optimizations, etc.). In particular, it also allowed us to debug the hideous array allocation bug we
experienced and ensure that the constant folding optimizations worked in the way we expected.

### CLI Testing

We also added more comprehensive CLI tests to thoroughly verify our refactored driver program. We
also test programs both using the JUnit harness (great for debugging) and the CLI (to ensure our CLI
has the same output as calling the compiler stages directly through JUnit).

## Work plan

During this assignment, we transitioned to using GitHub Projects to manage our work. We first
identified the major tasks associated with the assignment and created issues for each on the GitHub
Projects kanban board. We then created sub-tasks for each step of each major task and annotated them
by priority and size. Each task was then placed in the **Todo** column of the project, where it
would be moved to **In Progress** and finally **Finished** as progress was made.

The process of explicitly writing out the steps of each task and estimating their required work gave
us a better view of the entire assignment and allowed us to assign work more fairly. In addition, we
could more easily visualize progress in multiple areas and reduced the chance to block work by
delaying key dependencies.

This particular assignment is fairly free of blocking dependencies; the primary one was
that $\alpha$-renaming had to come before IR lowering to prevent scope-related bugs. Otherwise,
since we were
directly given the IR, the following major tasks (including their tests) could be completed in
parallel:

- IR Lowering
- IR Constant Folding
- AST Constant Folding
- Block Reorganizing
- CLI/Refactoring Compiler Pipeline
- Fixing PA3 Bugs

For precise detail on how tasks were assigned, see
our [GitHub Project](https://github.coecis.cornell.edu/orgs/cs4120-2026sp/projects/1)

## AI usage

We used AI to implement testing at massive scale (e.g. turning LeetCode problems into Eta tests). We
also used it for some menial refactors, like threading through extra parameters when we refactor a
function to take in extra parameters (like we did with the AST a lot). I also asked Claude Code to
grade our assignment and our implementation as we went, acting as a mini code reviewer. This helped
me find a lot of small bugs in the IR generator and the basic block re-orderer.

Claude Code wrote the IR Constant Folding visitor.

It was also
crucial for debugging: once, when I didn't know if we were generating incorrect IR for a particular
file    (`algo_enigma.eta`, which took a really long time to run: 240 seconds using the optimized
GraalVM image), I compiled a C equivalent on -O0 and went to compare the assembly (I did this
numerous times when debugging IR generation, since reading assembly made parsing the S-expressions
easier). The assembly and IR were too long to manually parsed, but it helped assure me that the
generated IR was actually correct (which, it ended up being, since the program ran; just, way slower
than the C version, which completed in less than half a second). We attribute this slowdown to the
fact that we're interpreting completely unoptimized bytecode (i.e. no inlining or array allocation
optimizations) with a very slow interpreter running on a language that interprets bytecode, on a
program with about 73 million recursive calls.

## Known problems

The following known problems given in PA3 grading feedback remain:

- Parsing issue with multiple assignment from variables, i.e. `x,y = y,x`; our parser does not allow
  this, but a correct parser would. If correctly working, we should be able to parse this statement
  as a multi assignment, with an assignables list on one side and an expression list on the other,
  both of which should be able to be a list of variable identifiers. We are not sure what other
  construct it is attempting to parse an equals sign for; if we had that, we could re-work the
  grammar to give the multi-assign
  higher priority. Debugging parsing errors is kind of hard with the IntelliJ debugger, so we
  couldn't cleanly figure out what it was trying to parse.
- `x: int[] = x` typechecks, even though it should not. This is because we typecheck the left hand
  side before checking the right hand side, giving the right hand side the type of the left hand
  side (allowing us to cleanly handle empty arrays). This means that we register the variable x when
  it is used in the right hand side. The correct solution is to pass through the context as a
  variable through type checking functions, instead of having it be a global state variable that is
  continuously updated. Then, we could continually thread it through and build upon it, and control
  exactly which context is used. This is a significant refactor that we didn't have time to do
  because of the short turnaround from PA3 to PA4.

## Comments

The PA3 feedback was late enough that the fix to the above issues (which were associated with PA3)
would have required a significant refactor in the type checker (see above) that we were not able to
complete in the time between receiving feedback and the PA4 due date.