# Bo Nix
![images](https://github.coecis.cornell.edu/user-attachments/assets/22d41c49-98ef-40cd-a7ac-edf59103fccd)\
**NetIDs:** ag2583 (Arnab Ghosh), amh334 (Adam Hoskin), clm357 (Cam Mazzacane), sz684 (Shawn Zou)\
Bo Nix is a Campiler.\
**Build System:** Gradle\
**Language:** Java

## Building and Running
First, Build: 
```bash
./gradlew build
```

```bash
# Using Gradle
./gradlew run --args="--lex -D output_dir input.eta"

# Or use the installed distribution
./build/install/etac/bin/etac --lex -D output_dir input.eta

# Show help
./build/install/etac/bin/etac --help
```

### Run tests
```bash
./gradlew test
```

## Design Documents
- [PA1 Design Doc](docs/pa/overview)
- [PA2 Design Doc](docs/pa/dd2.md)
- [PA3 Design Doc](docs/pa/dd3.md)
- [PA4 Design Doc](docs/pa/dd4.md)
- [PA5 Design Doc](docs/pa/dd5.md)
- [PA6 Design Doc](docs/pa/dd6.md)
