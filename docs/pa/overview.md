# Programming Assignment 1 - Implementing Lexical Analysis

## Metadata

Authors: Arnab Ghosh (ag2583), Adam Hoskin (amh445), Cam Mazzacane (clm357),
Shawn Zou (sz684)

Instructions to run the program:

Complete the following instructions from the project root directory (
`campiler`).
Ensure that you have Docker installed with the Docker Daemon running.

1. Build our Docker image using our custom `Dockerfile` built on top of
   charlessherk/cs4120-vm: `docker build -t campiler-4120 .`
2. Run the image:
   `docker run -it -v <absolute path to project root>:/home/student/shared campiler-4120`
3. Enjoy your virtual experience

## Summary

## Specification

## Design and Implementation

### Architecture

<!-- TODO document this properly somewhere in architecture:
We also copied over the CS 2112 Maybe into our codebase. -->

### Code design

### Programming

### Data structures

### Algorithms and implementation challenges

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

1. Environment work (writing the Dockerfile, CLI, and test harness; starting the
   repo)
2. Writing the lexer (i.e. using a lexer generator)
3. Identifying ambiguities and writing corresponding tests

We completed the majority of the work for this project in work session where 3-4
members were physically present in the same room. This gave us the luxury of
pair-programming the core parts of the lexer.

As a group, we bootstrapped the repo with Java 25, Gradle, JFlex, CUP, and
PicoCLI. Together we combed through the eta specification and added all the
token types and possible ambiguities into a Google document.

Then, we began work building the lexer. Using Prof. Myers' flex file as a
reference, we first created a skeleton Flex file.

From here, we moved the tokentypes into the flex file.
Meanwhile, we decided to write a few tests for a few sample eta programs.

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
Unlike most New Hampster men, however, Adam was dilligent: he studied arduously,
gaining a scholarship to 

