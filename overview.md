# Programming Assignment 2 - Syntactic Analysis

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

`./eth/eth -compilerpath . eth/tests/pa2/ethScript -v 9`

### Running Our Tests

Use gradle to run the provided tests: `gradle test` if you have installed
gradle, `./gradlew test`
otherwise.

## Summary

This assignment involved building a parser for the Eta programming language
using Java JFlex and CUP. Our approach was to design the AST, then write the
grammar,
which made the implementation process easier.

We used Java's sealed interfaces and pattern matching to exhaustively check
across all of the AST hierarchy.

Challenging parts / issues of the assignment included handling grammar
associativity quirks (e.g. array access),
dealing with Gradle build issues, and implementing pretty printing that
correctly preserved the structure of
parsed programs.

Key design decisions included:

- Putting procedures and functions into a single AST node type with an
  `isProcedure`
  flag and leaving the type checking for PA3
- using the same Assignment node for both single and multiple
  assignments by representing single assignments as singleton lists
- using `Maybe` to eliminate null-pointer exceptions

To ensure robustness, we used fuzzing for our tests, which mutates test
programs to catch edge cases we might not have considered manually. We also
extensively tested both AST construction and pretty printing output against
many and varied example programs and error cases.

## Specification

### Pretty-printing

Per Ed post #151, the assignment spec is ambiguous on the amount of parentheses
to use in the pretty-printer in certain cases. For example, some of our AST
nodes
store a list of children nodes when there can be a variable number of them, such
as parameters in a function definition. We initially wanted to print parentheses
for the list, and then parentheses for the arguments, so that a function with
the one parameter, x:int, prints this as ((x int)), which is indeed how it works
in the provided examples. However, in something like an assignment statement,
the assignment node also stores a list of assignment targets (since multiple
assignment is supported), but in "c3po: int = ’x’ + 47;", the target appears
as (c3p0 int) rather than the expected ((c3p0 int)).
single statements without blocks
do not require block parentheses. We made our pretty-printer match the given
test cases to reconcile these differences, but may have slightly differing
behavior from sample solutions in
other unclear cases.

The whitespace in our AST pretty-printing is not identical to the specification;
there are more line breaks for
readability
and empty lists have a space in between the parentheses. That said, the
non-whitespace content
matches
the official output and our output is correct in a
whitespace-insensitive environment.

### CLI

The specification for the `etac` cli says that it should support "any reasonable
combination of options". In the context of multiple cli arguments, i.e.
`etac --lex --parse <source files>`, we interpret this to mean that *both* a
`.lexed` and `.parsed` file are created for each source file. If lexing fails,
however, parsing will be impossible. In this event, we decided that the `.lexed`
output will
follow the PA1 spec, and the `.parsed` output will still be generated but
indicate that parsing could
not begin due to a lexing failure. This is accordance with the PA2 spec which
requires that a `.parsed` file is always output when you use the `--parse`
flag, and the same for `.lexed` files and the `--lex` flag.

We decided this because once more of the compiler is built out, each flag that
is *not* just a command to compile an Eta program will be used primarily for
debugging . It would create a lot of clutter if someone were to use every file
output cli flag, but that is up to the user -- an end user programming in
Eta would just use the `--compile` argument (or whatever it ends up being) and
not need to worry about this.

## Design and Implementation

### AST

Before designing the grammar (and, subsequently, our parser), we constructed our
AST.
All ASTNodes inherit from the ASTNode interface. Here is a graphical
demonstration of the class
hierarchy:

![AST class hierarchy diagram](docs/images/ASTNode.png)

Roughly, we split the AST into:

- Program-level (so `Program` or `Interface`)
- Global Definitions (like use statements, functions, global variables)
- Expressions (like RHS values)
    - Boolean Expressions
    - Arithmetic Expressions
    - Function Invocations
    - Variables
    - Array Access
- Statements
- Types
- Assignment Targets (like LHS values)
    - Array
    - Declaration
    - Underscore
    - Variable

Here is an example program (`binsearch.eta`) parsed using our AST:

```
binary_search(a: int[], x: int) : int {
    n:int = length(a)
    l:int = 0
    r:int = n-1

    while (l < r) {
        m:int = (l+r)/2
        if (a[m] < x) l = m+1
        else r = m
    }
    return l
}
```

![AST representation of binary search](docs/images/binary_search.png)

From here, we wrote the grammar using the AST as a reference. Using Java CUP, we
can construct an
AST from the grammar quite nicely.
directly from the parser (which is really nice). We've documented a few notable
decisions below:

#### Notable Decisions

- Because we support multiple assignments, we decided to re-use the same
  variable assignment AST
  node
  for both multiple and singular assignments (i.e.
  `Assignment(List<Target> targets, List<Expr> values)`).
  For traditional single assignments, we produce a singleton list on each side.
  Note (at first, we
  decided to try adding the logic for unifying the argument count on both sides,
  but we decided to
  punt this to the next assignment and include it as a part of our type system.
  While there is
  probably
  some preliminary ways to disqualify invalid structures, the trade-off of
  having logic strewn
  around
  the codebase is not worth the cost in our opinion.

- Right now, the AST folds procedures and functions into the same Node type with
  a `isProcedure`
  boolean flag. We thought that at the parsing level, they are pretty much the
  same.
  Semantically, procedures are functions that return `void`, so I think this
  decision meshes well with resolving procedures to functions with void return
  type.

### Grammar

We devised a relatively simple grammar after building the AST node hierarchy.
The Lexer defines the
set of terminals.
Non-terminals are roughly categorized into the following:

- The top-level
- Definitions
- Types
- Parameters
- Statements
- Assignments
- Expressions

We used CUP's built in `associativity` and `precedence` to implement the given
associativity specifications
and ensure determinism, including `nonassoc` on `IF` and `ELSE` to prevent
parsing conflicts.
Where we needed to perform conditional AST construction logic (say, to
distinguish procedures vs
functions or interfaces vs programs), we used CUP's inline Java for certain
conditional logic
(as well as AST construction logic).

### Pretty Printing / S-Expression Form

We used the given `CodeWriter, SExpPrinter`, and `CodeWriterSExpPrinter` files
to implement the bulk
of the pretty printing.
We defined the logic for when to create a new S-expressions and exactly what to
print as a recursive
function `printSExp`.
Some of the logic was custom tailored to each node to handle cases where lists
weren't in parentheses
(e.g. function calls).

### Architecture

The AST only contains type information as specified from lexical analysis.
We will implement a decorated AST with type information in whichever assignment
includes the
type-checking and semantic analysis step.

### Code design

#### Maybe

In order to eliminate Null-Pointer Exceptions, we decided to copy over the
`Maybe` monad from
CS2112 into our project. Ironically, our use of JFlex precludes the lexer from
`Maybe` (since the
generated code wouldn't handle the NoMaybeException, and extending JFlex's code
generation is not a
worthwhile endeavor).
However, we did use `Maybe` in the CUP grammar specification successfully (which
is important,
because it means our AST can use `Maybe` natively and avoid null-handling).

#### Driver program pipeline

Sometimes, the user will specify that they want to see both the lexer output and
the
parser output (i.e. by using both corresponding CLI flags). We can complete
these requests using a single pass through the lexer/parser pipeline for each
file, going only as far as we need in the pipeline to fulfill all CLI options.

Implementing this required us to deviate from the default way of doing JFlex and
CUP interface, i.e. passing the Lexer object directly into the Parser. Instead,
we made the `BufferedScanner` wrapper for the CUP class `Scanner` that stores a
list of pre-lexed tokens for later use. This enables separation of the lexing
phase from the parsing phase by storing lexed tokens in a format a CUP parser
can use later.

#### ASTNode Class Design

The ASTNode is a sealed interface, so it only allows selective inner members to
extend itself.
This allows us to take advantage of modern Java pattern matching, which brings
compiler-checked
exhaustivity.

### Programming

Our implementation strategy for the parser was top-down, as we knew which productions would require others. Overall
though, our implementation for the entire assignment was bottom up, since we had split the assignment into a few parts
and wanted to work on them in parallel.

We reused and revised the Lexer from PA1 to play nice with CUP.

Challenges we encountered were mostly centered around gradle issues, quirks in the associativity of the grammar (e.g.
array access) that were preserved in the AST, and pretty-printing.

Arnab rewrote the Lexer. Our initial sessions were focused on making the correct grammar and the AST. Later, we split
into a few groups; Arnab, Shawn, and Adam worked on extensively testing and revising the parser as necessary, Cam worked
on integrating the lexer and parser with the CLI, and Shawn worked on pretty-printing.

## Testing

Testing was done on a variety of example programs. We tested both the
AST and the resulting pretty printed text. We also have a few error test cases (
error_invalid_plus, error_question_mark, error_kmp_test) which checks that
invalid formations and types
return the appropriate unexpected token.

In addition, we wrote a fuzzer for automated tests to ensure that the parser
would be robust
even against programs that we didn't think of. More on that below.

### AST Unit Tests

We constructed a set of AST Unit test files (program.eta.ast) corresponding to
valid test programs,
containing the output of `.toString()` on the `program` ASTNode.
Since `ASTNode`s are Java Records, this provides a relatively natural and easy
way to manually
define AST specifications. We compared the parsed output to these files
directly, and used them to
track regressions and overall AST correctness.

#### AST Fuzzer Tests

We experimented with adding fuzzed unit tests for the parser. That meant that we
had to support
program generation and mutation.
Claude helped implement both. Right now, the fuzzing tests just mutate input
from a generatedly
correct program and verify that the output is also parsed correctly.
These tests aren't as helpful as we thought fuzzing would be (since we can't do
round-trip testing
w/ AST mutations, which would have been superb), but they are nonetheless
helpful.

We also included a basic AST mutator. We might use it in later assignments and
maybe implement
round-trip testing at some point.

### S-Expression Tests

We manually parsed a few sample programs into S-Expressions, as well. Since we
believed that the AST
tests covered correctness of tree generation, we mostly used these tests as a
test of correctness
for the printing logic rather than the tree formation. We also used these tests
to ensure that we
were inserting newlines properly. These are stored with a `.parsedsol `
extension to map the test
harness.

### Integration Tests

Mostly for our convenience, we also wrote a file `EthIntegrationTests.java` that
use a version of
`eth` stored in our repository to run the `pa2` tests on the gradle-generated
executable. These are
equivalent to a shell command running
`eth -compilerpath . eth/tests/pa2/ethScript -v -2 `. This
helped us
avoid regressions relatively easily since we included the staff-provided tests
in the IntelliJ
testing report.

## Work plan

We pair programmed a lot during this assignment as well. We had split the assignment into a few parts and wanted to work
on them in parallel.

We aimed to first finish translating the Lexer, then focus on making the correct
grammar and the AST.
Later, we split into a few groups after realizing the deadline was close than we thought;
Arnab, Shawn, and Adam worked
on extensively
testing and revising the parser as
necessary, Cam worked on integrating the lexer and parser with the CLI, and
Shawn worked on pretty-printing.

We came together near the deadline just to make sure we were ready to submit across the board.

## AI usage

We used Claude Code to write tests. Claude Code wrote a quite complicated fuzzed
test setup,
which includes a mutator for input. The idea is to use fuzzing for automated
tests.
Until we have a way to pretty print, we won't have great round-trip test
coverage
(which is the easiest way to take advantage of a fuzzer, combined with an AST
mutation system).
Claude's provided tests do provide a degree of security in that the parser
succeeds for
the fuzzed program generation.

Claude Code validated the correctness `.ast` files as a source of truth for
tests, and migrated them
over if
the AST changed. Claude also wrote a JSON serializer for the AST. We thought
this was a good use of
Claude,
as the JSON is not crucial to the assignment. However, the output JSON for a
given AST allowed us to
really easily and prettily visualize our AST for the sample programs using the
variety of JSON
tree/graph viewers online (one of which was used to genreate the graph in the MD
file).

Claude Code was also quite helpful in writing the cases for the pretty printer
and giving us
reasonable starting code, though we modified it for our purposes as it wasn't
perfect at
understanding the format.

What Claude Code did excel at, however, was one-shotting the bug in the
CodeWriterSexpPrinter. In `endList()`,
we were missing the line `writer.allowBreak(0)`. Upon fixing the bug, our output
immediately prettified.

We used Gemini Pro to write the
`src/main/java/ag2583/sz684/clm357/amh445/bonix/lexer/BufferedScanner.java` CUP
`Scanner` adapter. We came up with the idea for this solution to the driver
program pipelining ourselves, and knew it would be easily verifiable and easily
done by AI. We find AI very helpful for small, pre-planned modules like this.

## Known problems

N/A

## Comments

It felt like 90% of the struggle on this assignment was dealing with
integration. It's perhaps unavoidable, but this was awfully frusturating. One
useful piece of advice would have been to set up `.gitattributes` to enforce
which line separators are used -- this would have squashed *many* of our
problems long before they came up (really, it felt absurd how many of our issues
were due to line separator differences).