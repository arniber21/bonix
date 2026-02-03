# Bo Nix

![images](https://github.coecis.cornell.edu/user-attachments/assets/22d41c49-98ef-40cd-a7ac-edf59103fccd)\
**NetIDs:** ag2583 (Arnab Ghosh), amh334 (Adam Hoskin), clm357 (Cam Mazzacane),
sz684 (Shawn Zou)\
Bo Nix is a Campiler.\
**Build System:** Gradle\
**Language:** Java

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

## Design Documents

- [PA1 Design Doc](docs/pa/overview)
- [PA2 Design Doc](docs/pa/dd2.md)
- [PA3 Design Doc](docs/pa/dd3.md)
- [PA4 Design Doc](docs/pa/dd4.md)
- [PA5 Design Doc](docs/pa/dd5.md)
- [PA6 Design Doc](docs/pa/dd6.md)
