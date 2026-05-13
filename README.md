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

Compiler for Cornell's CS 4120 Eta and Rho languages. This PA6 submission
supports `.eta` / `.eti` as well as `.rh` / `.ri`, along with optimization
reporting, CFG dumps, register allocation, and Rho records/modules.

## Building and Running

### Running the Program:

#### Using Gradle (preferred)

On your local machine, ensure you have installed **Java 25**. From the project
root, run `./etac-build` to build the compiler distribution. Then run the
compiler with `./etac`.

Examples:

- Compile an Eta program: `./etac -libpath runtime/include runtime/examples/fact.eta`
- Compile a Rho program: `./etac -libpath src/test/resources/examples src/test/resources/examples/rho/point.rh`
- Emit IR and CFG snapshots:
  `./etac --irgen --optir initial --optir final --optcfg initial --optcfg final -D out -libpath src/test/resources/examples src/test/resources/examples/rho/point.rh`

##### GraalVM Native Image (new) (very cool)

If you want improved binary performance (around ~30%, in our manual tests, with a long-running
program), we added a Gradle command (`nativeCompile`) that uses GraalVM to generate a native
executable. We ran through every single one of our tests and a few long-standing brute-force
algorithms, generating a `default.iprof` performance profile. When running the `nativeCompile` command
in Gradle, you will utilize this generated `iprof` with the `PGO` option in GraalVM (profile guided
optimization) to build a faster binary. Requires GraalVM to be installed and is **NOT REQUIRED** at
all to run our program.

#### Interfaces and Runtime Files

- Standard Eta interfaces live in `runtime/include/`.
- Rho interface files use the `.ri` extension.

#### Using Docker

Complete the following instructions from the project root directory.
Ensure that you have Docker installed with the Docker Daemon running.

1. Build our Docker image using our custom `Dockerfile`:
   `docker build -t campiler-4120 .`
2. Run the image:
   `docker run -it -v <absolute path to shared folder>:/home/student/shared campiler-4120`
3. Ensure that the shared folder contains the compiler (this directory).
4. Enjoy your virtual experience.

## Design Documents

- [PA1 Design Doc](docs/pa1.md)
- [PA2 Design Doc](docs/pa2.md)
- [PA3 Design Doc](docs/pa3.md)
- [PA4 Design Doc](docs/pa4.md)
- [PA5 Design Doc](docs/pa5.md)
- [PA6 Overview / Design Doc](overview.md)
