package ag2583.sz684.clm357.amh445.bonix.integration;

import ag2583.sz684.clm357.amh445.bonix.cli.CliOptions;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import picocli.CommandLine;

final class MacAsmSupport {

    static final String MAC_ASM_TAG = "mac-asm";
    private static final Duration PROCESS_TIMEOUT = Duration.ofMinutes(5);

    private final MacAsmConfig config;

    private MacAsmSupport(MacAsmConfig config) {
        this.config = config;
    }

    static MacAsmSupport discover() {
        Path start = Path.of("").toAbsolutePath().normalize();
        Path repoRoot = findRepoRoot(start).orElseThrow(
            () -> new IllegalStateException(
                "Could not locate repo root from " + start));
        Path buildRoot = repoRoot.resolve("build/asm-mac-tests");
        Path runtimeRoot = repoRoot.resolve("macruntime");
        return new MacAsmSupport(new MacAsmConfig(
            buildRoot,
            runtimeRoot,
            PROCESS_TIMEOUT));
    }

    void verifyMacRuntime() throws Exception {
        if (!Files.isDirectory(config.runtimeRoot())) {
            throw new AssertionError(
                "Missing macruntime directory at " + config.runtimeRoot());
        }

        Path linketa = config.runtimeRoot().resolve("linketa.sh");
        Path buildRuntime = config.runtimeRoot().resolve("build-macos-runtime.sh");
        Path platformFlags = config.runtimeRoot().resolve("platform-flags.sh");
        ensureExecutable(linketa);
        ensureExecutable(buildRuntime);
        ensureExecutable(platformFlags);

        ProcessResult runtimeBuild = runProcess(
            List.of(buildRuntime.toString()),
            config.runtimeRoot(),
            config.timeout());
        if (!runtimeBuild.succeeded()) {
            throw new AssertionError(
                "Failed to build macOS runtime.\n" + runtimeBuild.describe());
        }
    }

    ExecutionResult compileAndRun(DockerAsmSupport.AsmCase asmCase) throws Exception {
        Path workDir = createCaseWorkDir(asmCase);
        Path assemblyDir = workDir.resolve("asm");
        Files.createDirectories(assemblyDir);

        CompilerResult compiler = compile(asmCase, assemblyDir);
        Path assemblyPath = compiler.assemblyPath().orElseGet(() -> {
            throw new AssertionError(
                "Compiler did not produce assembly for " + asmCase + ".\n"
                    + compiler.describe());
        });

        Path binaryPath = workDir.resolve(asmCase.baseName());
        ProcessResult linkerInvocation = runProcess(
            List.of(
                config.runtimeRoot().resolve("linketa.sh").toString(),
                "-o",
                binaryPath.toString(),
                assemblyPath.toString()),
            workDir,
            config.timeout());
        if (!linkerInvocation.succeeded()) {
            return new ExecutionResult(
                asmCase,
                compiler,
                linkerInvocation,
                ProcessResult.empty(),
                workDir);
        }

        ProcessResult programInvocation = runProcess(
            List.of(binaryPath.toString()),
            workDir,
            config.timeout());
        return new ExecutionResult(
            asmCase,
            compiler,
            linkerInvocation,
            programInvocation,
            workDir);
    }

    private CompilerResult compile(DockerAsmSupport.AsmCase asmCase, Path assemblyDir) {
        StringWriter stdout = new StringWriter();
        StringWriter stderr = new StringWriter();
        CommandLine cli = new CommandLine(new CliOptions());
        cli.setOut(new PrintWriter(stdout, true));
        cli.setErr(new PrintWriter(stderr, true));
        int exitCode = cli.execute(
            "-sourcepath", asmCase.sourceDir().toString(),
            "-libpath", asmCase.libDir().toString(),
            "-d", assemblyDir.toString(),
            asmCase.fileName());

        Path emittedAssembly = assemblyDir.resolve(replaceExtension(asmCase.fileName(), "s"));
        Maybe<Path> assemblyPath = Maybe.some(emittedAssembly).onlyIf(Files::exists);
        return new CompilerResult(exitCode, stdout.toString(), stderr.toString(),
            assemblyPath, emittedAssembly);
    }

    private ProcessResult runProcess(List<String> command, Path workingDir,
        Duration timeout) throws Exception {
        Process process = new ProcessBuilder(command)
            .directory(workingDir.toFile())
            .start();

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var stdoutFuture = executor.submit(
                () -> new String(process.getInputStream().readAllBytes(),
                    StandardCharsets.UTF_8));
            var stderrFuture = executor.submit(
                () -> new String(process.getErrorStream().readAllBytes(),
                    StandardCharsets.UTF_8));

            boolean finished = process.waitFor(timeout.toMillis(),
                TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new AssertionError(
                    "Timed out after " + timeout + " running: "
                        + String.join(" ", command));
            }

            return new ProcessResult(
                process.exitValue(),
                readFuture(stdoutFuture),
                readFuture(stderrFuture));
        }
    }

    private Path createCaseWorkDir(DockerAsmSupport.AsmCase asmCase) throws IOException {
        Path workDir = config.buildRoot()
            .resolve(sanitize(asmCase.corpusName()))
            .resolve(sanitize(asmCase.baseName()))
            .resolve(Long.toUnsignedString(System.nanoTime()));
        Files.createDirectories(workDir);
        return workDir;
    }

    private static void ensureExecutable(Path path) throws IOException {
        if (!Files.exists(path)) {
            throw new AssertionError("Missing runtime script " + path);
        }
        if (!path.toFile().canExecute() && !path.toFile().setExecutable(true)) {
            throw new IOException("Could not mark executable: " + path);
        }
    }

    private static Maybe<Path> findRepoRoot(Path start) {
        Path current = start;
        while (current != null) {
            if (Files.isRegularFile(current.resolve("build.gradle.kts"))) {
                return Maybe.some(current);
            }
            current = current.getParent();
        }
        return Maybe.none();
    }

    private static String replaceExtension(String fileName, String extension) {
        int dot = fileName.lastIndexOf('.');
        String baseName = dot > 0 ? fileName.substring(0, dot) : fileName;
        return baseName + "." + extension;
    }

    private static String sanitize(String value) {
        return value.replaceAll("[^A-Za-z0-9_.-]", "_");
    }

    private static String readFuture(java.util.concurrent.Future<String> future)
        throws InterruptedException, ExecutionException {
        return future.get();
    }

    record MacAsmConfig(Path buildRoot, Path runtimeRoot, Duration timeout) {}

    record CompilerResult(int exitCode, String stdout, String stderr,
                          Maybe<Path> assemblyPath, Path expectedAssemblyPath) {

        String describe() {
            return "exitCode=%d%nstdout:%n%s%nstderr:%n%s%nexpectedAssembly=%s"
                .formatted(exitCode, stdout, stderr, expectedAssemblyPath);
        }
    }

    record ProcessResult(int exitCode, String stdout, String stderr) {

        static ProcessResult empty() {
            return new ProcessResult(0, "", "");
        }

        boolean succeeded() {
            return exitCode == 0;
        }

        String describe() {
            return "exitCode=%d%nstdout:%n%s%nstderr:%n%s"
                .formatted(exitCode, stdout, stderr);
        }
    }

    record ExecutionResult(DockerAsmSupport.AsmCase testCase,
                           CompilerResult compiler,
                           ProcessResult linkerInvocation,
                           ProcessResult programInvocation,
                           Path workDir) {}
}
