# Programming Assignment 3 - Semantic Analysis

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

### Running Our Tests

Use gradle to run the provided tests: `gradle test` if you have installed
gradle, `./gradlew test`
otherwise.

## Summary

After fixing some PA2 issues, we added a type checker that type-checks ASTs with the formal Eta type
system specification. It generates a decorated Typed AST, compatible with a few small
optimizations (constant folding and logic simplification, mostly). We then upgraded the CLI to
support type checking.

## Specification

PA2 fixes:

We made at least one test case for each problem found in our previous submission for parser.
These include, but are not limited to:

- Failure to accept trailing comma in array init (comma_array.eta)
- Not allowing semicolon in use stmt (use_semi.eta)
- UMINUS terminal (double_negative.eta)

Changes:

Empty array and indices of empty array can be any array type.
We may change this in the future.

We support sequential definitions like ```a:int, b:bool, c:int[]```.

When importing two .eti files which share some common function with the same
signature, we allow the typecheck to pass. We plan to fail it at runtime (as per Ed).
However, files with two of the same function definition, function signature, or variable declaration
will fail at typecheck.

Initializing global arrays is rejected at typecheck. We did this for a few reasons:

- All characters are legal, so it's not the lexer's job.
- Array initializations are allowed everywhere that is not global, so adding a rule
  to parser felt a bit arbitrary. Also, it was difficult to integrate into the existing
  infrastructure.

### CLI

#### FileController

We realized mid-way through implementation that the `TypeChecker` class would have to interact with
io to resolve imports. That is a nightmarish proposition. So, we decided to create an
abstraction to handle all of the annoying IO operations so that TypeChecker didn't have to deal with
closing streams, handling errors, proper directory structuring, etc.

The `FileController` interface lets us easily read and write strings and lines to files. It
automatically resolves folders as mandated by the specification (`libpath`, `sourcepath`, `-D`,
etc.). It also contains some methods for dealing with file paths. This simplified our CLIController
significantly, and made resolving imports in the Type Checker extremely easy and simple. Yay :)

## Design and Implementation

### Typed AST

Our Typed AST is a thin layer over our original AST, simply adding typing information (an extra
`Type type` parameter). Here is a node hierarchy, which is extremely similar to the `ASTNode`:
![TypedASTNode.png](docs/images/TypedASTNode.png)

For reference, this is what `ASTNode`'s hierarchy looked like:
![ASTNode.png](docs/images/ASTNode.png)

#### Location Information

Compared to last assignment, it also adds location information: `int line, int column`. This is
because the error messages in the spec require us to keep track of the location of each AST Node.
We actually didn't thread this through when we completed PA2, so we had to go back to our `ASTNode`
class and add location information (requiring us to modify the `parser.cup` file to thread through
the locations as well, from the JFlex).

#### Optimization Passes

We were very excited to start optimizing our programs. We implemented basic constant folding and
evaluation, expression simplification (i.e. $x + 0$), control flow simplification (`while(false)`,
`if(false)`, etc.), and unreachable code deletion. They are implemented as functions that take in a
given `TypedProgram` and return a transformed `TypedProgram` using immutable nodes.

```java
static TypedProgram runAllOptimizationPasses(TypedProgram node) {
    return eliminateUnreachableCode(simplifyControlFlow(foldConstants(node)));
}
```

### Type Checker

Our `TypeChecker` class takes in a given `Program` and transforms it into a `TypedProgram`
recursively. It performs evaluation of the typing judgements as directed by the Eta type
specification, which tells us how to check programs, statements, global definitions, and expressions
in turn. The methods are a direct implementation of these inference rules.

#### Resolving Imports

We used the approach directed by Prof. Myers to resolve imports, namely peeling an interface from
each import file and recursively importing their neighbors. To ensure that we didn't run into any
mututual dependency circles, we maintained a set of already imported interfaces. We also use the
aforementioned `FileController` to handle IO as to eliminate any IO logic (error handling, streams,
etc.) from spilling over into the `TypeChecker` (whose job is just to check types cleanly, not deal
with random IO problems).

#### Typing Contexts

We implemented our typing contexts as a mutable stack of HashMaps, in `MapStackTypingContext.java`
because is a relatively easy to work with data structure that effectively handles scope. We used an
interface in case we wanted to change it. One design decision is that we don't attach the symbol
tables as a part of decorating the AST. We recognize that we will have to do this eventaully for
code generation.
We will implement this in the future by attaching the
current block's own typing context (its entry in the stack) to each block.

## Testing

### Updating Old Tests

Since we threaded through the line numbers from the Lexer to the Parser to the Typed AST, we needed
to update previous tests that relied on `.toString()` output to store the location as well.

### Unit Tests

The great thing about `TypeChecker` is that it is just a Java class operating on pretty normal and
programmer-controlled data structures, so we could just use regular unit tests. We wrote a lot of
unit tests for the type checker, achieving coverage of each of the inference rules. In addition, we
ensured each of the programs from the previous tests type-checked, and added end-to-end file tests
for typing (both positive and negative).

## AI usage

We used Claude Code to write tests for the type checker, and update some of the tests after changing
the structure of ASTNode to thread through position information (among other similar repetitive
tasks).

Claude Code helped us with finding deficiencies in our overview
document. It was good at localized, repetitive tasks for which there
was infrastructure, but not precise tasks. We also used OpenAI codex to long-running grade our
assignment. It caught our missing `-D` behavior and a few other small miscellaneous errors.

## Work plan

Arnab implemented the initial type-checker according to the specification. Cam worked on testing and
the CLI, as well as making sure the type checker was up to spec. Adam worked on threading through
location information from Lexer -> Parser -> Type Checker. Shawn worked on fixing a lot of
type-checker issues, old issues with the PA2, a lot of grammar-related issues resulting from
catching old bugs, and with finalizing the design document.

## Known problems

N/A

## Comments

Too many edge cases :(

Error formatting was fairly irksome. 