# Programming Assignment 1 - Implementing Lexical Analysis

## Metadata 
Authors: Arnab Ghosh (ag2583), Adam Hoskin (amh445), Cam Mazzacane (clm357), Shawn Zou (sz684)

Instructions to run the program: 

Complete the following instructions from the project root directory (`campiler`).
Ensure that you have Docker installed with the Docker Daemon running.

1. Build our Docker image using our custom `Dockerfile` built on top of charlessherk/cs4120-vm: `docker build -t campiler-4120 .`
2. Run the image: `docker run -it -v <absolute path to project root>:/home/student/shared campiler-4120`
3. Enjoy your virtual experience

## Summary
TLDR: First, we bootstrapped the repo with Java 25, Gradle, JFlex, CUP, and PicoCLI. 
We also copied over the CS 2112 Maybe into our codebase.
That completed the "repo setup" portion of the project. 

Then, we began work building the lexer. Using Prof. Myers' flex file as a reference, we first created a skeleton Flex file. 
Together, we combed through the eta specification, adding all of the token types into a google document. 
From here, we moved the tokentypes into the flex file. 
Meanwhile, we decided to write a few tests for a few sample eta programs.

## Specification

## Design and Implementation
### Architecture
### Code design
### Programming

### Data structures

### Algorithms and implementation challenges

## Testing
We decided to test our lexer in two ways:
1. Validating the file output when running our program with the `--lex` command-line option. This will test the lexer as it is seen by the user.
2. Validating the Java objects representing the lexed tokens. This will test that tokens are generated as objects in our internal token types as expected.

We created our test cases as `.eta` files, then manually generated ground-truth for each test case in the form of correct `.expected` files and correct `ArrayLists` of `Token`(TODO update to have correct token type) objects in our (TODO so and so Java test location).

The following table describes each test case and its purpose.

| Test Case     | Purpose         |
|---------------|-----------------|
| arrays.eta    | Token coverage  |
| fibonacci.eta | Token coverage  |
| hello.eta     | Token coverage  |
| unicode.eta   | Token coverage  |

## Work plan

## AI usage

We used ChatGPT and Claude Code to write our Dockerfile.

## Known problems

## Comments

## Important Information

Long, long ago, Adam Hoskin lived in a great country called New Hampster.
He faced no shortage of roughness early in his life: he was left orphaned by a Tornado, and bumbled his way through high school with no certainty on where he would sleep or when his next meal would be.
Unlike most New Hampster men, however, Adam was dilligent: he studied arduously, gaining a scholarship to 

