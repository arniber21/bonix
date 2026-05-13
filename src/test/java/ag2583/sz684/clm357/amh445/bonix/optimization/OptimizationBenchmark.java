package ag2583.sz684.clm357.amh445.bonix.optimization;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

/// Native-runtime benchmark: compiles every program in the `irtest` corpus
/// twice (optimizations off and on), links the generated assembly with the
/// macOS Eta runtime, verifies stdout against the sibling `.expected`, then
/// reports median wall-clock execution time of the produced binaries.
///
/// This is intentionally excluded from the default `test` task: it is macOS-
/// only and much slower than unit tests. Run with `./gradlew asmBenchTest`.
@Tag("asm-bench")
@EnabledOnOs(OS.MAC)
class OptimizationBenchmark {

    private static final Path PROJECT_ROOT = Path.of(".").toAbsolutePath()
        .normalize();
    private static final Path DIR = PROJECT_ROOT.resolve(
        "src/test/resources/benchmarks-heavy");
    private static final Path LIBPATH = PROJECT_ROOT.resolve(
        "src/test/resources/examples");
    private static final Path RUNTIME_ROOT = PROJECT_ROOT.resolve("macruntime");
    private static final Path ETAC = PROJECT_ROOT.resolve("etac");
    private static final Path LINKETA = RUNTIME_ROOT.resolve("linketa.sh");
    private static final Path BUILD_RUNTIME = RUNTIME_ROOT.resolve(
        "build-macos-runtime.sh");
    private static final Path PLATFORM_FLAGS = RUNTIME_ROOT.resolve(
        "platform-flags.sh");
    private static final int WARMUP = 1;
    private static final int RUNS = 3;
    private static final int PROCESS_TIMEOUT_SEC = 300;
    private static final double HEAVY_THRESHOLD_MS = 2_000.0;

    @BeforeAll
    static void verifyMacRuntime() throws Exception {
        if (!Files.isDirectory(RUNTIME_ROOT)) {
            throw new IllegalStateException(
                "Missing macruntime directory at " + RUNTIME_ROOT);
        }
        ensureExecutable(ETAC);
        ensureExecutable(LINKETA);
        ensureExecutable(BUILD_RUNTIME);
        ensureExecutable(PLATFORM_FLAGS);
        runProcess(RUNTIME_ROOT, BUILD_RUNTIME.toString());
    }

    @Test
    void reportOptimizationImpactAcrossCorpus() throws Exception {
        if (!Files.isDirectory(DIR)) {
            System.out.println("Benchmark dir not found: " + DIR);
            return;
        }

        List<Path> programs;
        try (var stream = Files.list(DIR)) {
            programs = stream
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".eta"))
                .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                .toList();
        }
        if (programs.isEmpty()) {
            System.out.println("No benchmarks found in " + DIR);
            return;
        }

        Path tmp = Files.createTempDirectory("bonix-opt-bench-");
        List<Row> rows = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (Path p : programs) {
            try {
                rows.add(bench(p, tmp));
            } catch (Exception e) {
                skipped.add(p.getFileName().toString() + ": " + e.getMessage());
            }
        }

        // Worst speedup first (optimized slower than baseline rises to top).
        rows.sort(Comparator.comparingDouble(Row::speedupRatio));

        System.out.println();
        System.out.println(
            "=== Optimization impact (native macOS executable, median runtime) ===");
        System.out.printf(Locale.US,
            "%-44s  %10s  %10s  %10s  %10s%n",
            "Program", "Off (ms)", "On (ms)", "On/Off", "Speedup");
        System.out.println("-".repeat(94));
        for (Row r : rows) {
            System.out.printf(Locale.US,
                "%-44s  %10.2f  %10.2f  %10.2fx  %9.1f%%%n",
                r.name, r.offMs, r.onMs, r.onOverOffRatio(), r.speedupPct());
        }
        if (!rows.isEmpty()) {
            System.out.println("-".repeat(94));
            printSummaryRow("TOTAL (" + rows.size() + " programs)", rows);

            System.out.println();
            printGeomeanRow("GEOMEAN (all programs)", rows);

            List<Row> heavyRows = rows.stream()
                .filter(r -> r.offMs >= HEAVY_THRESHOLD_MS)
                .toList();
            if (!heavyRows.isEmpty()) {
                printSummaryRow("TOTAL (off >= %.0f ms, %d programs)".formatted(
                    HEAVY_THRESHOLD_MS, heavyRows.size()), heavyRows);
                printGeomeanRow("GEOMEAN (off >= %.0f ms)".formatted(
                    HEAVY_THRESHOLD_MS), heavyRows);
            }
        }
        if (!skipped.isEmpty()) {
            System.out.println("\nSkipped:");
            for (String s : skipped) {
                System.out.println("  " + s);
            }
        }
        System.out.println();
    }

    private record Row(String name, double offMs, double onMs) {

        double speedupRatio() {
            return offMs / Math.max(0.000_001, onMs);
        }

        double onOverOffRatio() {
            return onMs / Math.max(0.000_001, offMs);
        }

        double speedupPct() {
            return 100.0 * (offMs - onMs) / Math.max(0.000_001, offMs);
        }
    }

    private record CompilerResult(int exitCode, String stdout, String stderr,
                                  Path assemblyPath) {

        String describe() {
            return "exitCode=%d%nstdout:%n%s%nstderr:%n%s%nassembly=%s"
                .formatted(exitCode, stdout, stderr, assemblyPath);
        }
    }

    private record ProcessResult(int exitCode, String stdout, String stderr) {

    }

    private static Row bench(Path file, Path tmp) throws Exception {
        String filename = file.getFileName().toString();
        String baseName = baseName(filename);
        Path stage = tmp.resolve(baseName);
        Files.createDirectories(stage);

        String expected = Files.readString(expectedFileFor(file));

        Path offBin = buildBinary(filename, baseName, stage.resolve("off"),
            false);
        Path onBin = buildBinary(filename, baseName, stage.resolve("on"),
            true);

        verifyOutput(offBin, expected, filename, "off");
        verifyOutput(onBin, expected, filename, "on");

        return new Row(filename, medianRunMs(offBin), medianRunMs(onBin));
    }

    private static Path buildBinary(String filename, String baseName, Path stage,
        boolean optimizeEnabled) throws Exception {
        Path assemblyDir = stage.resolve("asm");
        Files.createDirectories(assemblyDir);

        CompilerResult compile = compile(filename, assemblyDir,
            optimizeEnabled);
        if (compile.exitCode != 0) {
            throw new IllegalStateException("Compile failed for " + filename
                + " (" + (optimizeEnabled ? "on" : "off") + ")\n"
                + compile.describe());
        }
        if (!Files.exists(compile.assemblyPath())) {
            throw new IllegalStateException(
                "Compiler did not emit assembly for " + filename
                    + " at " + compile.assemblyPath());
        }

        Path bin = stage.resolve(baseName + (optimizeEnabled ? ".on" : ".off"));
        runProcess(stage, LINKETA.toString(),
            "-o", bin.toString(), compile.assemblyPath().toString());
        return bin;
    }

    private static CompilerResult compile(String filename, Path assemblyDir,
        boolean optimizeEnabled) throws Exception {
        List<String> cmd = new ArrayList<>();
        cmd.add(ETAC.toString());
        cmd.add("-sourcepath");
        cmd.add(DIR.toString());
        cmd.add("-libpath");
        cmd.add(LIBPATH.toString());
        cmd.add("-d");
        cmd.add(assemblyDir.toString());
        if (!optimizeEnabled) {
            cmd.add("-O");
        }
        cmd.add(filename);

        ProcessResult result = runProcessCapture(PROJECT_ROOT,
            cmd.toArray(String[]::new));
        return new CompilerResult(result.exitCode(), result.stdout(),
            result.stderr(),
            assemblyDir.resolve(baseName(filename) + ".s"));
    }

    private static Path expectedFileFor(Path sourceFile) {
        return sourceFile.resolveSibling(
            baseName(sourceFile.getFileName().toString()) + ".expected");
    }

    private static void printSummaryRow(String label, List<Row> rows) {
        double sumOff = rows.stream().mapToDouble(r -> r.offMs).sum();
        double sumOn = rows.stream().mapToDouble(r -> r.onMs).sum();
        double avgPct = 100.0 * (sumOff - sumOn) / Math.max(0.000_001, sumOff);
        System.out.printf(Locale.US,
            "%-44s  %10.2f  %10.2f  %10.2fx  %9.1f%%%n",
            label, sumOff, sumOn, sumOn / sumOff, avgPct);
    }

    private static void printGeomeanRow(String label, List<Row> rows) {
        double meanLog = rows.stream()
            .mapToDouble(r -> Math.log(r.onOverOffRatio()))
            .average()
            .orElse(0.0);
        double geomeanRatio = Math.exp(meanLog);
        double speedupPct = 100.0 * (1.0 - geomeanRatio);
        System.out.printf(Locale.US,
            "%-44s  %10s  %10s  %10.2fx  %9.1f%%%n",
            label, "-", "-", geomeanRatio, speedupPct);
    }

    private static String baseName(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot >= 0 ? filename.substring(0, dot) : filename;
    }

    private static void verifyOutput(Path bin, String expected,
        String programName, String mode) throws Exception {
        ProcessResult r = runProcessCapture(bin.getParent(), bin.toString());
        if (r.exitCode != 0) {
            throw new IllegalStateException(
                mode + " binary for " + programName + " exited "
                    + r.exitCode + "\nstderr:\n" + r.stderr);
        }
        if (!r.stderr.isEmpty()) {
            throw new IllegalStateException(
                mode + " binary for " + programName
                    + " wrote to stderr:\n" + r.stderr);
        }
        if (!r.stdout.equals(expected)) {
            throw new IllegalStateException(
                mode + " output mismatch for " + programName);
        }
    }

    private static double medianRunMs(Path bin) throws Exception {
        for (int i = 0; i < WARMUP; i++) {
            runProcessCapture(bin.getParent(), bin.toString());
        }
        double[] times = new double[RUNS];
        for (int i = 0; i < RUNS; i++) {
            long start = System.nanoTime();
            runProcessCapture(bin.getParent(), bin.toString());
            long end = System.nanoTime();
            times[i] = (end - start) / 1_000_000.0;
        }
        Arrays.sort(times);
        return times[RUNS / 2];
    }

    private static void runProcess(Path workdir, String... cmd) throws Exception {
        ProcessResult r = runProcessCapture(workdir, cmd);
        if (r.exitCode != 0) {
            throw new IllegalStateException(
                "Command failed (exit " + r.exitCode + "): "
                    + String.join(" ", cmd) + "\n" + r.stderr);
        }
    }

    private static ProcessResult runProcessCapture(Path workdir, String... cmd)
        throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        if (workdir != null) {
            pb.directory(workdir.toFile());
        }
        Process proc = pb.start();
        boolean done = proc.waitFor(PROCESS_TIMEOUT_SEC, TimeUnit.SECONDS);
        if (!done) {
            proc.destroyForcibly();
            throw new IllegalStateException(
                "Timed out: " + String.join(" ", cmd));
        }
        String out = new String(proc.getInputStream().readAllBytes());
        String err = new String(proc.getErrorStream().readAllBytes());
        return new ProcessResult(proc.exitValue(), out, err);
    }

    private static void ensureExecutable(Path path) throws Exception {
        if (!Files.exists(path)) {
            throw new IllegalStateException("Missing required script " + path);
        }
        if (!path.toFile().canExecute() && !path.toFile().setExecutable(true)) {
            throw new IllegalStateException(
                "Could not mark script executable: " + path);
        }
    }
}
