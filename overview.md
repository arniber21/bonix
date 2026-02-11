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


## Design and Implementation

### AST


### Grammar

### Architecture

### Code design

#### Maybe

In order to eliminate Null-Pointer Exceptions, we have decided to copy over the `Maybe` monad from
CS2112 into our project. Ironically, our use of JFlex precludes the lexer from `Maybe` (since the
generated code wouldn't handle the NoMaybeException, and extending JFlex's code generation is not a
worthwhile endeavor).


### Programming

## Testing


## Work plan

## AI usage

We used Claude Code to write tests. 

## Known problems

N/A

## Comments

N/A