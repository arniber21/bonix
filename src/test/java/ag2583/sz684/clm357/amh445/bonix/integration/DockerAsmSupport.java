package ag2583.sz684.clm357.amh445.bonix.integration;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import ag2583.sz684.clm357.amh445.bonix.cli.CliOptions;
import ag2583.sz684.clm357.amh445.util.maybe.Maybe;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import picocli.CommandLine;

final class DockerAsmSupport {

    static final String DOCKER_ASM_TAG = "docker-asm";
    private static final List<String> DEFAULT_IGNORED = List.of(
        "algo_enigma.eta",
        "pow.eta");
    private static final String IMAGE_NAME = "sileiren/cs4120-env:v2";
    private static final Path SHARED_ROOT = Path.of("/home/student/shared");
    private static final Path RUNTIME_DIR = Path.of("/home/student/runtime");
    private static final Duration PROCESS_TIMEOUT = Duration.ofMinutes(3);

    private final DockerAsmConfig config;

    private DockerAsmSupport(DockerAsmConfig config) {
        this.config = config;
    }

    static DockerAsmSupport discover() {
        Path start = Path.of("").toAbsolutePath().normalize();
        Path repoRoot = findRepoRoot(start).orElseThrow(
            () -> new IllegalStateException(
                "Could not locate repo root from " + start));
        Path buildRoot = repoRoot.resolve("build/asm-docker-tests");
        return new DockerAsmSupport(new DockerAsmConfig(
            repoRoot,
            buildRoot,
            IMAGE_NAME,
            SHARED_ROOT,
            RUNTIME_DIR,
            PROCESS_TIMEOUT));
    }

    static Stream<AsmCase> allPositiveCases() throws IOException {
        Path irDir = TestResources.EXAMPLES.resolve("irtest");
        Path asmDir = TestResources.EXAMPLES.resolve("asmtest");
        AsmCorpus irCorpus = new AsmCorpus("irtest", irDir, irDir, DEFAULT_IGNORED);
        AsmCorpus asmCorpus = new AsmCorpus("asmtest", asmDir, irDir, List.of());
        return Stream.concat(loadCorpus(irCorpus), loadCorpus(asmCorpus));
    }

    void verifyDockerEnvironment() throws Exception {
        ProcessResult imageInspect = runProcess(List.of(
            "docker",
            "image",
            "inspect",
            config.imageName()), config.repoRoot(), config.timeout());
        if (!imageInspect.succeeded()) {
            throw new AssertionError(
                "Docker image " + config.imageName() + " is unavailable.\n"
                    + imageInspect.describe());
        }

        ProcessResult runtimeCheck = runDockerCommand("test -x /home/student/runtime/linketa.sh");
        if (!runtimeCheck.succeeded()) {
            throw new AssertionError(
                "Docker runtime is missing /home/student/runtime/linketa.sh.\n"
                    + runtimeCheck.describe());
        }
    }

    ExecutionResult compileAndRun(AsmCase asmCase) throws Exception {
        Path workDir = createCaseWorkDir(asmCase);
        Path assemblyDir = workDir.resolve("asm");
        Files.createDirectories(assemblyDir);

        CompilerResult compiler = compile(asmCase, assemblyDir);
        Path assemblyPath = compiler.assemblyPath().orElseGet(() -> {
            throw new AssertionError(
                "Compiler did not produce assembly for " + asmCase + ".\n"
                    + compiler.describe());
        });

        DockerRunArtifacts artifacts = new DockerRunArtifacts(
            workDir.resolve("link.log"),
            workDir.resolve("program.stdout"),
            workDir.resolve("program.stderr"),
            workDir.resolve("run-in-docker.sh"));
        Files.writeString(artifacts.scriptPath(),
            renderDockerScript(assemblyPath, artifacts, binaryNameFor(asmCase)),
            StandardCharsets.UTF_8);

        ProcessResult dockerInvocation = runDockerCommand(
            "bash " + shellQuote(toSharedPath(artifacts.scriptPath()).toString()));

        String linkerOutput = readIfExists(artifacts.linkLog()).orElse("");
        String programStdout = readIfExists(artifacts.programStdout()).orElse("");
        String programStderr = readIfExists(artifacts.programStderr()).orElse("");
        return new ExecutionResult(asmCase, compiler, dockerInvocation,
            linkerOutput, programStdout, programStderr, workDir);
    }

    private CompilerResult compile(AsmCase asmCase, Path assemblyDir) {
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

    private ProcessResult runDockerCommand(String script) throws Exception {
        return runProcess(List.of(
            "docker",
            "run",
            "--rm",
            "--entrypoint", "/bin/bash",
            "--platform", "linux/amd64",
            "-v", config.repoRoot() + ":" + config.sharedRoot(),
            config.imageName(),
            "--noprofile",
            "--norc",
            "-lc",
            script), config.repoRoot(), config.timeout());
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

    private String renderDockerScript(Path assemblyPath, DockerRunArtifacts artifacts,
        String binaryName) {
        Path sharedAssembly = toSharedPath(assemblyPath);
        Path sharedLinkLog = toSharedPath(artifacts.linkLog());
        Path sharedProgramStdout = toSharedPath(artifacts.programStdout());
        Path sharedProgramStderr = toSharedPath(artifacts.programStderr());
        return """
            #!/bin/bash
            set -euo pipefail
            cp %s /home/student/runtime/examples/%s.s
            cd /home/student/runtime
            ./linketa.sh examples/%s.s -o examples/%s >%s 2>&1
            ./examples/%s >%s 2>%s
            """.formatted(
            shellQuote(sharedAssembly.toString()),
            binaryName,
            binaryName,
            binaryName,
            shellQuote(sharedLinkLog.toString()),
            binaryName,
            shellQuote(sharedProgramStdout.toString()),
            shellQuote(sharedProgramStderr.toString()));
    }

    private Path createCaseWorkDir(AsmCase asmCase) throws IOException {
        Path workDir = config.buildRoot()
            .resolve(sanitize(asmCase.corpusName()))
            .resolve(sanitize(asmCase.baseName()))
            .resolve(Long.toUnsignedString(System.nanoTime()));
        Files.createDirectories(workDir);
        return workDir;
    }

    private String binaryNameFor(AsmCase asmCase) {
        return sanitize(asmCase.corpusName() + "-" + asmCase.baseName())
            + "-" + Long.toUnsignedString(System.nanoTime());
    }

    private Path toSharedPath(Path hostPath) {
        Path normalizedHost = hostPath.toAbsolutePath().normalize();
        Path normalizedRoot = config.repoRoot().toAbsolutePath().normalize();
        if (!normalizedHost.startsWith(normalizedRoot)) {
            throw new IllegalArgumentException(
                "Path is outside repo root: " + normalizedHost);
        }
        return config.sharedRoot().resolve(normalizedRoot.relativize(normalizedHost));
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

    private static Stream<AsmCase> loadCorpus(AsmCorpus corpus) throws IOException {
        if (!Files.isDirectory(corpus.sourceDir())) {
            return Stream.of();
        }
        return Files.list(corpus.sourceDir())
            .filter(Files::isRegularFile)
            .filter(path -> path.getFileName().toString().endsWith(".eta"))
            .filter(path -> !corpus.ignoredFiles().contains(path.getFileName().toString()))
            .sorted(Comparator.comparing(path -> path.getFileName().toString()))
            .map(path -> new AsmCase(
                corpus.name(),
                corpus.sourceDir(),
                corpus.libDir(),
                path.getFileName().toString(),
                corpus.sourceDir().resolve(replaceExtension(
                    path.getFileName().toString(), "expected"))));
    }

    private static String replaceExtension(String fileName, String extension) {
        int dot = fileName.lastIndexOf('.');
        String baseName = dot > 0 ? fileName.substring(0, dot) : fileName;
        return baseName + "." + extension;
    }

    private static String sanitize(String value) {
        return value.replaceAll("[^A-Za-z0-9_.-]", "_");
    }

    private static Maybe<String> readIfExists(Path path) {
        if (!Files.exists(path)) {
            return Maybe.none();
        }
        return Maybe.fromCatching(() -> Files.readString(path), IOException.class);
    }

    private static String shellQuote(String value) {
        return "'" + value.replace("'", "'\"'\"'") + "'";
    }

    private static String readFuture(java.util.concurrent.Future<String> future)
        throws InterruptedException, ExecutionException {
        return future.get();
    }

    record AsmCorpus(String name, Path sourceDir, Path libDir,
                     List<String> ignoredFiles) {}

    record AsmCase(String corpusName, Path sourceDir, Path libDir,
                   String fileName, Path expectedPath) {

        String baseName() {
            int dot = fileName.lastIndexOf('.');
            return dot > 0 ? fileName.substring(0, dot) : fileName;
        }

        @Override
        public String toString() {
            return corpusName + "/" + fileName;
        }
    }

    record DockerAsmConfig(Path repoRoot, Path buildRoot, String imageName,
                           Path sharedRoot, Path runtimeDir, Duration timeout) {}

    record CompilerResult(int exitCode, String stdout, String stderr,
                          Maybe<Path> assemblyPath, Path expectedAssemblyPath) {

        String describe() {
            return "exitCode=%d%nstdout:%n%s%nstderr:%n%s%nexpectedAssembly=%s"
                .formatted(exitCode, stdout, stderr, expectedAssemblyPath);
        }
    }

    record DockerRunArtifacts(Path linkLog, Path programStdout,
                              Path programStderr, Path scriptPath) {}

    record ProcessResult(int exitCode, String stdout, String stderr) {

        boolean succeeded() {
            return exitCode == 0;
        }

        String describe() {
            return "exitCode=%d%nstdout:%n%s%nstderr:%n%s"
                .formatted(exitCode, stdout, stderr);
        }
    }

    record ExecutionResult(AsmCase testCase, CompilerResult compiler,
                           ProcessResult dockerInvocation, String linkerOutput,
                           String programStdout, String programStderr,
                           Path workDir) {}
}
