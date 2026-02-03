# Programming Assignment 1 - Implementing Lexical Analysis

## Metadata

Authors: Arnab Ghosh (ag2583), Adam Hoskin (amh445), Cam Mazzacane (clm357),
Shawn Zou (sz684)

### Running the Program:

#### Using Gradle (preferred)

On your local machine, ensure you have installed the **Java 25** runtime. Then,
in our directory,
run the
`./etac-build` script (which just runs the `./gradlew installDist` command).
Then, you can run the
compiler using
`./etac`, which is a script that just redirects output to the compiled
executable. That actual
generated executable lives in `/build/install/etac/bin/etac`.

#### Using Docker / the Test Harness

Complete the following instructions from the project root directory (
`campiler`).
Ensure that you have Docker installed with the Docker Daemon running.

1. Build our Docker image using our custom `Dockerfile` built on top of
   charlessherk/cs4120-vm:
   `docker build -t campiler-4120 .`
2. Run the image:
   `docker run -it -v <absolute path to shared folder>:/home/student/shared campiler-4120`
    1. Ensure that the shared folder contains the compiler (this directory).
3. Enjoy your virtual experience (using the test harness)

To run the test harness from inside the Docker image, run:

`eth -compilerpath shared/<project root> eth/tests/pa1/ethScript`

## Summary

We used PicoCLI to set up the CLI. Wrapper code around PicoCLI lives in
`CliOptions.java`, which
tracks what options the user specifies through the CLI.
The CLI's business logic lives in `CliController.java` (decides which branch to
execute based on the
options).
We used JFlex to generate our lexer. The specification lives in
`src/main/jflex/lexer.jflex`.
The `CliController` directly instantiates a Lexer on the input stream and writes
token-by-token the
lexed output, breaking on error.

## Specification

## Design and Implementation

### Lexer

Each different token variant is a record class that extends the sealed `Token`
interface.
This allows us to granularly specify what attributes the different tokens have
while letting us take
advantage of modern Java's exhaustiveness checker (and pattern matching).

### Architecture

<!-- TODO document this properly somewhere in architecture:
We also copied over the CS 2112 Maybe into our codebase. -->

### Code design

#### Number Tokens

The $\eta$ specification gives the valid range of integers as numbers
between $-2^{63}$ and $2^{63}-1$. Since the lexer will interpret all `-` symbols
as separate tokens, we need a data type for integer tokens that can hold numbers
between $0$ and $2^{63}$ inclusive.

The `long` primitive in Java is able to hold numbers up to $2^{63}-1$, which is
one less than what we need. Fortunately, the Java standard library has methods
in the `Long` class to treat the `long` type as a 64-bit unsigned integer. This
gives us room to use the `long` primitive, saving us space and time as compared
to using `BigInt` or `String` to store numbers.

For numbers too large to be stored in `long` after lexing, we catch such
errors in the lexer and represent them with a special
`NAN` token. This follows the principle of lexing as much as possible and
allowing the parser to decide whether lexed constructs are valid in $\eta$.

### Programming

### Data structures

### Algorithms and implementation challenges

Much of the difficulty for this stage of the assignment centered on
bootstrapping the repository
with an efficient structure and good tooling to make future projects easier.

## Testing

We decided to test our lexer in two ways:

1. Validating the file output when running our program with the `--lex`
   command-line option. This will test the lexer as it is seen by the user.
2. Validating the Java objects representing the lexed tokens. This will test
   that tokens are generated as objects in our internal token types as expected.

We created our test cases as `.eta` files, then manually generated ground-truth
for each test case in the form of correct `.expected` files and correct
`ArrayLists` of `Token`(TODO update to have correct token type) objects in our (
TODO so and so Java test location).

We wrote our own test harness in `TODO` rather than using the given `eth` test
harness to
maximize testing flexibility and minimize the possibility of confusing tests
given to us with tests we wrote ourselves.

We wrote our test cases to cover as wide a range as possible of both valid
tokens and edge cases. The purpose of each test case is documented in `TODO`.

## Work plan

We broke the assignment into three main tasks:

1. Environment work (writing the Dockerfile, CLI, and test harness;
   starting/bootstrapping the
   repo)
2. Writing the lexer (i.e. using a lexer generator)
3. Identifying ambiguities and writing corresponding tests

Beginning step 2 depends on the partial completion of step 1. After these
initial blocks of work, the rest of
the project can be completed independently; the lexer is updated as tests are
made, and the Dockerfile for Java 25 is made to work with the given `eth` test
harness.

With this in mind, we decided to complete the
majority of the initial work in work sessions where 3-4
members were physically present in the same room. This allowed us to
pair-program the core parts of the assignment so that all group members are
capable of working on their own time.

These initial sessions consisted of:

- Bootstrapping the repo with Java 25, Gradle, JFlex, CUP, and
  PicoCLI.
- Combing through the eta specification and added all the
  token types into a Google document.
- Creating a skeleton flex file based on Prof. Myers' flex file as a
  reference, then filling it in

## AI usage

We used ChatGPT and Claude Code to write our Dockerfile. We chose to do this
because the validity of a Dockerfile is easily verified (just build
and run it!) and writing it is not particularly interesting or challenging
compared to the rest of the program.

## Known problems

## Comments

## Important Information

Long, long ago, Adam Hoskin lived in a great country called New Hampster.
He faced no shortage of roughness early in his life: he was left orphaned by a
Tornado, and bumbled his way through high school with no certainty on where he
would sleep or when his next meal would be.