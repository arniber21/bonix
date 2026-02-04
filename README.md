
<h1 align=center> 
   Bo Nix
</h1>

<p align=center>
<img src="https://github.coecis.cornell.edu/user-attachments/assets/22d41c49-98ef-40cd-a7ac-edf59103fccd" width="200px" alt="images">
<img src="https://github.coecis.cornell.edu/user-attachments/assets/682968af-376a-4357-9fc3-5a582c17ff67" width="200px" alt="F-ujycv2_400x400">
<img src="https://github.coecis.cornell.edu/user-attachments/assets/c708c5d8-4536-4249-89d9-f9d393656a20" width="200px" alt="my-cat-is-so-cute-v0-at5ivl55oioa1 jpg copy">
</p>

<p align=center>
<strong>NetIDs:</strong> ag2583 (Arnab Ghosh), amh334 (Adam Hoskin), clm357 (Cam Mazzacane), sz684 (Shawn Zou)
<strong>Build System:</strong> Gradle
<strong>Java</strong>
</p>
<p align=center>
<i align=center>Bo Nix is a Campiler.</i>
</p>

## About
Campiler for the $\eta$ language. For Cornell's CS 4120 (Introduction to Campilers) course. 

## Building and Running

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

## Design Documents

- [PA1 Design Doc](overview.md)
- [PA2 Design Doc](docs/pa/dd2.md)
- [PA3 Design Doc](docs/pa/dd3.md)
- [PA4 Design Doc](docs/pa/dd4.md)
- [PA5 Design Doc](docs/pa/dd5.md)
- [PA6 Design Doc](docs/pa/dd6.md)
