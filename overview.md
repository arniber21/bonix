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

We wrote the Lexer to be as simple as possible. From the $\eta$ specification, we wrote a JFlex file
using Prof. Myers' as a reference.
Where conflicts arose, we opted to rely on Java's built-in data types as much as possible (e.g. `codePoint`, unsigned
`Long`s).
The JFlex file uses sealed interfaces to manage the Token hierarchy.
We wrote the CLI using PicoCLI, which sits on a thin wrapper which calls the lexer on the input
stream and prints each token to an output stream.

## Specification

When lexing `"_bonix"`, the lexer returns `"_"` and then `"id bonix"`.
This is intentional (Ed); we chose to have the parser will raise the alarm, not the lexer, to keep the lexer simple.

## Design and Implementation

### Lexer

Each different token variant is a record class that extends the sealed `Token`
interface.
This allows us to granularly specify what attributes the different tokens have
while letting us take
advantage of modern Java's exhaustiveness checker (and pattern matching).
Token types were extracted from the $\eta$ specification. We decided to keep the lexer as simple
as possible and forward most complexity to the parser.

### Architecture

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

### Code design

#### Maybe

In order to eliminate Null-Pointer Exceptions, we have decided to copy over the `Maybe` monad from
CS2112 into our project. Ironically, our use of JFlex precludes the lexer from `Maybe` (since the
generated code wouldn't handle the NoMaybeException, and extending JFlex's code generation is not a
worthwhile endeavor).

#### Token Type Hierarchy

The `Token` sealed interface allows us to specify precisely what attributes each lexeme stores
depending on token type.
Crucially, it also allows us to easily customize `toString()` behavior, which heavily simplifies and
modularizes the implementation of the lexing-only mode. Each token type is a record that extends
`Token`. A few special token types, such as the `CharacterLiteral` or `StringLiteral` have a few
other methods (i.e. for escaping characters).

Unfortunately, sealed interfaces don't allow default implementations for the `toString()` method.
So, we defined an inherited `String locationNameAsString()` default method in the interface and have
each token type override their `toString()` method with `locationAsString` accordingly.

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

We implemented our Lexer bottom-up; first defining the tokens and then writing the states.
This made it easier to keep track of what tokens we still had to handle.
Afterwards, writing the states was comparatively simpler, since
we just needed to focus on handling lexing errors.

### Data structures

We used a StringBuilder to handle special characters while scanning strings.

### Algorithms and implementation challenges

Much of the difficulty for this stage of the assignment centered on
bootstrapping the repository
with an efficient structure and good tooling to make future projects easier.

Codepoints were used to handle Unicode rather than chars.

## Testing

We decided to test our lexer in two ways:

1. Validating the file output when running our program with the `--lex`
   command-line option. This will test the lexer as it is seen by the user.
2. Validating the Java objects representing the lexed tokens. This will test
   that tokens are generated as objects in our internal token types as expected.

We created our test cases as `.eta` files, then manually generated ground-truth
for each test case in the form of correct `.lexedsol` files and correct
`ArrayLists` of `Token` objects in `tests/resources/examples`.

We wrote our own test harness in `tests/resources/examples` rather than using the given `eth` test
harness to maximize testing flexibility and minimize the possibility of confusing tests
given to us with tests we wrote ourselves.

We wrote our test cases to cover as wide a range as possible of both valid
tokens and edge cases. The purpose of each test case should be
related to the name of the test in `tests/resources/examples`.

Of note were the complex test cases on escape handling in characters in strings,
whether they be a simple `\n` or an invalid hex code. These test cases passed
through making lexing more vigilant.

We also discovered through testing that the lexer would continue to output lexed tokens despite
having already encountered an error. To remedy this (since the `eth` test cases output the error and then stop),
we created an error state in the lexer (like a dead state in a DFA) that prevents it from doing any action once it
encounters an error, ensuring that if an error is encountered, the last token is a `LexError` token.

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

N/A

## Comments

N/A

## Important Information

Long, long ago, Adam Hoskin lived in a great country called New Hampster.
He faced no shortage of roughness early in his life: he was left orphaned by a
Tornado, and bumbled his way through high school with no certainty on where he
would sleep or when his next meal would be.