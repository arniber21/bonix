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

## Specification

TODO: talk about how we resolved pretty-printing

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

### Grammar

### Architecture

### Code design

#### Maybe

In order to eliminate Null-Pointer Exceptions, we have decided to copy over the
`Maybe` monad from
CS2112 into our project. Ironically, our use of JFlex precludes the lexer from
`Maybe` (since the
generated code wouldn't handle the NoMaybeException, and extending JFlex's code
generation is not a
worthwhile endeavor).

#### Driver program pipeline

Sometimes, the user will specify that they want to see both the lexer output and
the
parser output (i.e. by using both corresponding CLI flags). We can complete
these requests using a single pass through the lexer/parser pipeline for each
file, going only as far as we need. TOOD: Cam finish this section

### Programming

## Testing

TODO: document why kmp_test and error_invalid_plus fails (it's intentional) or
make kmp_test and error_invalid_plus

## Work plan

## AI usage

We used Claude Code to write tests. TODO: Elaborate on our pipeline for doing
this, exactly how we did it

We used Gemini Pro to write the
`src/main/java/ag2583/sz684/clm357/amh445/bonix/lexer/BufferedScanner.java` CUP
`Scanner` adapter. We came up with the idea for this solution to the driver
program pipelining ourselves, and knew it would be easily verifiable and easily
done by AI. We find AI very helpful for small, pre-planned modules like this.

## Known problems

N/A

## Comments

N/A