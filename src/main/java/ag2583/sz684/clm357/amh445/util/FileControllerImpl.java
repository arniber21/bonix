package ag2583.sz684.clm357.amh445.util;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/// Filesystem-backed FileController with configured source/lib/diagnostic roots.
public class FileControllerImpl implements FileController {

    private final Path sourceRoot;
    private final Path libRoot;
    private final boolean explicitLibRoot;
    private final Maybe<Path> diagnosticDir;

    public FileControllerImpl() {
        this(Maybe.none(), Maybe.none(), Maybe.none());
    }

    public FileControllerImpl(Maybe<Path> sourcePath, Maybe<Path> libPath,
        Maybe<Path> diagnosticDir) {
        this.sourceRoot = sourcePath.orElse(Path.of("."));
        this.libRoot = libPath.orElse(Path.of("."));
        this.explicitLibRoot = libPath.isPresent();
        this.diagnosticDir = diagnosticDir;
    }

    public Path sourceRoot() {
        return sourceRoot;
    }

    public Path libRoot() {
        return libRoot;
    }

    public Maybe<Path> diagnosticDir() {
        return diagnosticDir;
    }

    @Override
    public Path resolveSourceFile(Path sourceFile) {
        if (sourceFile.isAbsolute()) return sourceFile;
        Path cwdRelative = Path.of(".").resolve(sourceFile);
        if (Files.exists(cwdRelative)) return cwdRelative;
        return sourceRoot.resolve(sourceFile);
    }

    @Override
    public Maybe<Path> resolveInterfaceFile(String moduleName) {
        for (String ext : List.of(".eti", ".ri")) {
            Path fileName = Path.of(moduleName + ext);
            for (Path root : interfaceRoots()) {
                Path candidate = root.resolve(fileName);
                if (Files.exists(candidate)) {
                    return Maybe.some(candidate);
                }
            }
            Path sourceCandidate = sourceRoot.resolve(fileName);
            if (Files.exists(sourceCandidate)) {
                return Maybe.some(sourceCandidate);
            }
        }
        return Maybe.none();
    }

    @Override
    public Maybe<Path> resolveRhoInterfaceFile(String moduleName) {
        Path fileName = Path.of(moduleName + ".ri");
        for (Path root : interfaceRoots()) {
            Path candidate = root.resolve(fileName);
            if (Files.exists(candidate)) {
                return Maybe.some(candidate);
            }
        }
        Path sourceCandidate = sourceRoot.resolve(fileName);
        if (Files.exists(sourceCandidate)) {
            return Maybe.some(sourceCandidate);
        }
        return Maybe.none();
    }

    @Override
    public Maybe<Path> resolveSourceModuleFile(String moduleName) {
        for (String ext : List.of(".eta", ".rh")) {
            Path fileName = Path.of(moduleName + ext);
            Path libCandidate = libRoot.resolve(fileName);
            if (Files.exists(libCandidate)) {
                return Maybe.some(libCandidate);
            }
            Path sourceCandidate = sourceRoot.resolve(fileName);
            if (Files.exists(sourceCandidate)) {
                return Maybe.some(sourceCandidate);
            }
        }
        return Maybe.none();
    }

    @Override
    public Maybe<Path> resolveRhoSourceModuleFile(String moduleName) {
        Path fileName = Path.of(moduleName + ".rh");
        Path libCandidate = libRoot.resolve(fileName);
        if (Files.exists(libCandidate)) {
            return Maybe.some(libCandidate);
        }
        Path sourceCandidate = sourceRoot.resolve(fileName);
        if (Files.exists(sourceCandidate)) {
            return Maybe.some(sourceCandidate);
        }
        return Maybe.none();
    }

    @Override
    public Path createOutputPath(Path relativeSourcePath, String fileExtension) {
        String fileName = relativeSourcePath.getFileName().toString();
        String baseName = stripExtension(fileName);
        String outputFileName = baseName + "." + fileExtension;
        Path sourceParent = relativeSourcePath.getParent();

        if (diagnosticDir.isPresent()) {
            Path diagnosticBase = diagnosticDir.orElse(Path.of("."));
            ensureDirectoryExists(diagnosticBase);
            if (sourceParent != null) {
                Path relativeParent = normalizeRelativeSubpath(sourceParent);
                Path outputDir = diagnosticBase.resolve(relativeParent);
                ensureDirectoryExists(outputDir);
                return outputDir.resolve(outputFileName);
            }
            return diagnosticBase.resolve(outputFileName);
        }

        if (sourceParent != null) {
            ensureDirectoryExists(sourceParent);
            return sourceParent.resolve(outputFileName);
        }
        return Path.of(outputFileName);
    }

    @Override
    public boolean ensureDirectoryExists(Path directory) {
        try {
            Files.createDirectories(directory);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public Maybe<String> readString(Path filePath) {
        return Maybe.fromCatching(() -> Files.readString(filePath), IOException.class);
    }

    @Override
    public Maybe<List<String>> readLines(Path filePath) {
        return Maybe.fromCatching(() -> Files.readAllLines(filePath), IOException.class);
    }

    @Override
    public boolean writeString(Path filePath, String contents) {
        if (!ensureParentDirectoryExists(filePath)) {
            return false;
        }
        try {
            Files.writeString(filePath, contents);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public boolean writeLines(Path filePath, List<String> lines) {
        if (!ensureParentDirectoryExists(filePath)) {
            return false;
        }
        try {
            Files.write(filePath, lines);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public boolean exists(Path filePath) {
        return Files.exists(filePath);
    }

    private boolean ensureParentDirectoryExists(Path filePath) {
        Path parent = filePath.getParent();
        return parent == null || ensureDirectoryExists(parent);
    }

    private String stripExtension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot > 0 ? fileName.substring(0, dot) : fileName;
    }

    private Path normalizeRelativeSubpath(Path path) {
        if (!path.isAbsolute()) {
            return path;
        }
        Path root = path.getRoot();
        return root == null ? path : root.relativize(path);
    }

    private List<Path> interfaceRoots() {
        if (explicitLibRoot) {
            return List.of(libRoot);
        }
        return List.of(
            libRoot,
            Path.of("runtime/include"),
            Path.of("../runtime/include")
        );
    }
}
