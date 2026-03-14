<h1 align=center> 
   Bo Nix
</h1>

<p align=center>
<img src="https://github.coecis.cornell.edu/user-attachments/assets/22d41c49-98ef-40cd-a7ac-edf59103fccd" width="200px" alt="images">
<img src="https://github.coecis.cornell.edu/user-attachments/assets/682968af-376a-4357-9fc3-5a582c17ff67" width="200px" alt="F-ujycv2_400x400">
<img src="https://github.coecis.cornell.edu/user-attachments/assets/c708c5d8-4536-4249-89d9-f9d393656a20" width="200px" alt="my-cat-is-so-cute-v0-at5ivl55oioa1 jpg copy">
</p>

<p align=center>
<strong>NetIDs:</strong> ag2583 (Arnab Ghosh), amh445 (Adam Hoskin), clm357 (Cam Mazzacane), sz684 (Shawn Zou)
<strong>Build System:</strong> Gradle
<strong>Java</strong>
</p>
<p align=center>
<i align=center>Bo Nix is a Campiler.</i>
</p>

## About

Campiler for the $\eta$ language. For Cornell's CS 4120 (Introduction to
Campilers) course.

## Building and Running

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
algorithms, generating a `default.iprof` performance profile. When running the `nativeCompile` command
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

## Design Documents

- [PA1 Design Doc](docs/pa1.md)
- [PA2 Design Doc](docs/pa2.md)
- [PA3 Design Doc](docs/pa3.md)
- [PA4 Design Doc](overview.md)
- ~~[PA5 Design Doc](docs/dd5.md)~~
- ~~[PA6 Design Doc](docs/dd6.md)~~
