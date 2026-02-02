# Programming Assignment 1 - Implementing Lexical Analysis

## Metadata

Authors: Arnab Ghosh (ag2583), Adam Hoskin (amh445), Cam Mazzacane (clm357), Shawn Zou (sz684)

### Running the Program:

#### Using Gradle (preferred)

On your local machine, ensure you have installed the **Java 25** runtime. Then, in our directory,
run the
`./etac-build` script (which just runs the `./gradlew installDist` command). Then, you can run the
compiler using
`./etac`, which is a script that just redirects output to the compiled executable. That actual
generated executable lives in `/build/install/etac/bin/etac`.

#### Using Docker / the Test Harness

Complete the following instructions from the project root directory (`campiler`).
Ensure that you have Docker installed with the Docker Daemon running.

1. Build our Docker image using our custom `Dockerfile` built on top of charlessherk/cs4120-vm:
   `docker build -t campiler-4120 .`
2. Run the image:
   `docker run -it -v <absolute path to shared folder>:/home/student/shared campiler-4120`
    1. Ensure that the shared folder contains the compiler (this directory).
3. Enjoy your virtual experience (using the test harness)

## Summary

We used PicoCLI to set up the CLI. Wrapper code around PicoCLI lives in `CliOptions.java`, which
tracks what options the user specifies through the CLI.
The CLI's business logic lives in `CliController.java` (decides which branch to execute based on the
options).
We used JFlex to generate our lexer. The specification lives in `src/main/jflex/lexer.jflex`.
The `CliController` directly instantiates a Lexer on the input stream and writes token-by-token the
lexed output, breaking on error.

## Specification

## Design and Implementation

### Lexer

Each different token variant is a record class that extends the sealed `Token` interface.
This allows us to granularly specify what attributes the different tokens have while letting us take
advantage of modern Java's exhaustiveness checker (and pattern matching).

### Architecture

### Code design

### Programming

### Data structures

### Algorithms and implementation challenges

Much of the difficulty for this stage of the assignment centered on bootstrapping the repository
with an efficient structure and good tooling to make future projects easier.

## Testing

We decided to test our lexer in two ways:

1. Validating the file output when running our program with the `--lex` command-line option. This
   will test the lexer as it is seen by the user.
2. Validating the Java objects representing the lexed tokens. This will test that tokens are
   generated as objects in our internal token types as expected.

We created our test cases as `.eta` files, then manually generated ground-truth for each test case
in the form of correct `.expected` files and correct `ArrayLists` of `Token`(TODO update to have
correct token type) objects in our (TODO so and so Java test location).

The following table describes each test case and its purpose.

| Test Case     | Purpose        |
|---------------|----------------|
| arrays.eta    | Token coverage |
| fibonacci.eta | Token coverage |
| hello.eta     | Token coverage |
| unicode.eta   | Token coverage |

## Work plan

## AI usage

We used ChatGPT and Claude Code to write our Dockerfile.

## Known problems

## Comments

## Important Information

Long, long ago, Adam Hoskin lived in a great country called New Hampster.
He faced no shortage of roughness early in his life: he was left orphaned by a Tornado, and bumbled
his way through high school with no certainty on where he would sleep or when his next meal would
be.
Unlike most New Hampster men, however, Adam was dilligent: he studied arduously, gaining a
scholarship to 

