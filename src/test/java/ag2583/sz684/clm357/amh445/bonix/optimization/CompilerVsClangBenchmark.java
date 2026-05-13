package ag2583.sz684.clm357.amh445.bonix.optimization;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/// Cross-compiler benchmark: compares this compiler's output (via etac
/// + linketa.sh) against `clang` at `-O0`, `-O1`, `-O2`, `-O3` on a small
/// curated suite of programs that target specific optimization patterns
/// (tail recursion, loop-invariant calls, strength reduction, etc.).
///
/// Each benchmark is a triple in `src/test/resources/benchmarks/`:
/// - `<name>.eta` — Eta source.
/// - `<name>.c`   — semantically-equivalent C source.
/// - `<name>.expected` — required stdout (correctness check).
///
/// The runner builds every binary, asserts each produces `.expected`,
/// then runs each `RUNS` times after `WARMUP` warmup runs and reports
/// the median wall-clock time. The table is sorted with the worst
/// `ours / clang -O3` ratio first — those are the programs to investigate.
///
/// Slow (~1 minute per program) and depends on a host `clang` plus the
/// macOS `linketa.sh` runtime, so it is excluded from the default `test`
/// task via the `clang-bench` JUnit tag. Run with `./gradlew clangBenchTest`.
@Tag("clang-bench")
class CompilerVsClangBenchmark {

    private static final Path PROJECT_ROOT = Path.of(".").toAbsolutePath()
        .normalize();
    private static final Path BENCH_DIR = PROJECT_ROOT.resolve(
        "src/test/resources/benchmarks");
    /// Where `io.eti` / `conv.eti` (the interface files etac needs) live.
    private static final Path LIBPATH = PROJECT_ROOT.resolve(
        "src/test/resources/examples");
    private static final Path ETAC = PROJECT_ROOT.resolve("etac");
    private static final Path LINKETA = PROJECT_ROOT.resolve(
        "macruntime/linketa.sh");
    private static final int WARMUP = 1;
    private static final int RUNS = 5;
    private static final int PROCESS_TIMEOUT_SEC = 120;

    @Test
    void compareAgainstClangAcrossCorpus() throws Exception {
        if (!Files.isDirectory(BENCH_DIR)) {
            System.out.println("Benchmark dir not found: " + BENCH_DIR);
            return;
        }
        List<Benchmark> benches = discover();
        if (benches.isEmpty()) {
            System.out.println("No benchmarks found in " + BENCH_DIR);
            return;
        }

        Path tmp = Files.createTempDirectory("etac-bench-");
        List<Result> rows = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (Benchmark b : benches) {
            try {
                rows.add(runOne(b, tmp));
            } catch (Exception e) {
                skipped.add(b.name + ": " + e.getMessage());
            }
        }

        // Worst-vs-best-clang first.
        rows.sort(Comparator
            .comparingDouble((Result r) -> r.oursMs / r.clangMs[3])
            .reversed());

        printTable(rows, skipped);
    }

    private record Benchmark(String name, Path eta, Path c, Path expected) {

    }

    private record Result(String name, double oursMs, double[] clangMs) {

    }

    private static List<Benchmark> discover() throws IOException {
        List<Benchmark> out = new ArrayList<>();
        try (var stream = Files.list(BENCH_DIR)) {
            for (Path p : stream
                .filter(Files::isRegularFile)
                .filter(f -> f.toString().endsWith(".eta"))
                .sorted(Comparator.comparing(
                    f -> f.getFileName().toString()))
                .toList()) {
                String base = p.getFileName().toString()
                    .replace(".eta", "");
                Path c = BENCH_DIR.resolve(base + ".c");
                Path expected = BENCH_DIR.resolve(base + ".expected");
                if (Files.exists(c) && Files.exists(expected)) {
                    out.add(new Benchmark(base, p, c, expected));
                }
            }
        }
        return out;
    }

    private Result runOne(Benchmark b, Path tmp) throws Exception {
        Path oursBin = buildOurs(b, tmp);
        Path[] clangBins = new Path[4];
        for (int i = 0; i < 4; i++) {
            clangBins[i] = buildClang(b, "-O" + i, tmp);
        }

        String expected = Files.readString(b.expected);
        verify(oursBin, expected, "ours", b.name);
        for (int i = 0; i < 4; i++) {
            verify(clangBins[i], expected, "clang -O" + i, b.name);
        }

        double oursMs = medianRunMs(oursBin);
        double[] clangMs = new double[4];
        for (int i = 0; i < 4; i++) {
            clangMs[i] = medianRunMs(clangBins[i]);
        }
        return new Result(b.name, oursMs, clangMs);
    }

    private Path buildOurs(Benchmark b, Path tmp) throws Exception {
        Path stage = tmp.resolve(b.name);
        Files.createDirectories(stage);
        // etac writes <input>.s next to the input. Copy the .eta in.
        Path stagedEta = stage.resolve(b.name + ".eta");
        Files.copy(b.eta, stagedEta,
            java.nio.file.StandardCopyOption.REPLACE_EXISTING);

        runProcess(stage, ETAC.toString(),
            "-libpath", LIBPATH.toString(),
            stagedEta.toString());

        Path s = stage.resolve(b.name + ".s");
        if (!Files.exists(s)) {
            throw new IllegalStateException(
                "etac produced no .s for " + b.name);
        }
        Path bin = stage.resolve(b.name + ".ours");
        runProcess(stage, LINKETA.toString(),
            "-o", bin.toString(), s.toString());
        return bin;
    }

    private Path buildClang(Benchmark b, String optLevel, Path tmp)
        throws Exception {
        Path stage = tmp.resolve(b.name);
        Files.createDirectories(stage);
        Path bin = stage.resolve(b.name + ".clang" + optLevel);
        runProcess(stage, "clang",
            "-arch", "x86_64",
            optLevel,
            "-o", bin.toString(),
            b.c.toString());
        return bin;
    }

    private void verify(Path bin, String expected, String label,
        String benchName) throws Exception {
        ProcessResult r = runProcessCapture(bin.getParent(),
            bin.toString());
        if (r.exit != 0) {
            throw new IllegalStateException(
                label + " for " + benchName + " exited " + r.exit);
        }
        if (!r.stdout.equals(expected)) {
            throw new IllegalStateException(
                label + " for " + benchName + " produced wrong output");
        }
    }

    private double medianRunMs(Path bin) throws Exception {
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

    private void runProcess(Path workdir, String... cmd) throws Exception {
        ProcessResult r = runProcessCapture(workdir, cmd);
        if (r.exit != 0) {
            throw new IllegalStateException(
                "Command failed (exit " + r.exit + "): "
                    + String.join(" ", cmd) + "\n" + r.stderr);
        }
    }

    private ProcessResult runProcessCapture(Path workdir, String... cmd)
        throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd);
        if (workdir != null) pb.directory(workdir.toFile());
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

    private record ProcessResult(int exit, String stdout, String stderr) {

    }

    private void printTable(List<Result> rows, List<String> skipped) {
        System.out.println();
        System.out.println("=== Compiler vs Clang baseline ===");
        System.out.printf(Locale.US,
            "%-30s  %10s  %10s  %10s  %10s  %10s  %10s  %10s%n",
            "Benchmark", "ours (ms)", "-O0 (ms)", "-O1 (ms)",
            "-O2 (ms)", "-O3 (ms)", "ours/-O1", "ours/-O3");
        System.out.println("-".repeat(124));
        for (Result r : rows) {
            System.out.printf(Locale.US,
                "%-30s  %10.2f  %10.2f  %10.2f  %10.2f  %10.2f  %10.2fx %10.2fx%n",
                r.name, r.oursMs,
                r.clangMs[0], r.clangMs[1], r.clangMs[2], r.clangMs[3],
                r.oursMs / r.clangMs[1], r.oursMs / r.clangMs[3]);
        }
        if (!rows.isEmpty()) {
            double sumOurs = rows.stream().mapToDouble(r -> r.oursMs).sum();
            double sumO1 = rows.stream().mapToDouble(r -> r.clangMs[1]).sum();
            double sumO3 = rows.stream().mapToDouble(r -> r.clangMs[3]).sum();
            System.out.println("-".repeat(124));
            System.out.printf(Locale.US,
                "%-30s  %10.2f  %10s  %10.2f  %10s  %10.2f  %10.2fx %10.2fx%n",
                "TOTAL", sumOurs, "-",
                sumO1, "-", sumO3,
                sumOurs / sumO1, sumOurs / sumO3);
        }
        if (!skipped.isEmpty()) {
            System.out.println("\nSkipped:");
            for (String s : skipped) System.out.println("  " + s);
        }
        System.out.println();
    }
}
