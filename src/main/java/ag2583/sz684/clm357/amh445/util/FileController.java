package ag2583.sz684.clm357.amh445.util;

import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.nio.file.Path;
import java.util.List;

public interface FileController {

    /// Resolve a source file against the configured source root.
    Path resolveSourceFile(Path sourceFile);

    /// Resolve `<moduleName>.eti` against configured interface search roots; falls through to `.ri`.
    Maybe<Path> resolveInterfaceFile(String moduleName);

    /// Resolve `<moduleName>.ri` (Rho interface) against configured interface search roots.
    Maybe<Path> resolveRhoInterfaceFile(String moduleName);

    /// Resolve `<moduleName>.eta` source file against configured source/lib roots; falls through to `.rh`.
    Maybe<Path> resolveSourceModuleFile(String moduleName);

    /// Resolve `<moduleName>.rh` (Rho source) against configured source/lib roots.
    Maybe<Path> resolveRhoSourceModuleFile(String moduleName);

    /// Build diagnostic output path for `{sourceBaseName}.{fileExtension}` and ensure parent dirs.
    Path createOutputPath(Path relativeSourcePath, String fileExtension);

    /// Ensure the directory exists, creating it recursively when needed.
    boolean ensureDirectoryExists(Path directory);

    /// Read whole-file contents.
    Maybe<String> readString(Path filePath);

    /// Read all lines from a file.
    Maybe<List<String>> readLines(Path filePath);

    /// Write whole-file contents (overwrite).
    boolean writeString(Path filePath, String contents);

    /// Write line-oriented contents (overwrite).
    boolean writeLines(Path filePath, List<String> lines);

    /// Check if a file or directory exists.
    boolean exists(Path filePath);
}
