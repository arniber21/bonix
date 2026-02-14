package ag2583.sz684.clm357.amh445.bonix;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/// Centralized enum for managing test resource paths and system properties.
/// This ensures all tests reference resources in a consistent, type-safe manner.
public enum TestResources {
    /// Root directory for all test resources
    ROOT("src/test/resources/"),

    /// Directory containing example .eta programs
    EXAMPLES("src/test/resources/examples/"),

    /// Directory containing lexer-only test files
    LEXER_EXAMPLES("src/test/resources/examples/lexer/");

    private final String path;

    TestResources(String path) {
        this.path = path;
    }

    /// @return the path as a String
    public String path() {
        return path;
    }

    /// @return the path as a Path object
    public Path asPath() {
        return Paths.get(path);
    }

    /// Resolve a file relative to this resource directory
    ///
    /// @param fileName the file name to resolve
    /// @return the full path as a Path object
    public Path resolve(String fileName) {
        return Paths.get(path + fileName);
    }

    @Override
    public String toString() {
        return path;
    }

    /// Reads a file and strips `\r` so comparisons work across platforms.
    public static String readNormalized(Path path) throws IOException {
        return Files.readString(path).replace("\r", "");
    }

    /// Reads a file, striping all whitespace
    public static String readIgnoreWhitespace(Path path) throws IOException {
        return Files.readString(path).replaceAll("\\s", "");
    }
}
