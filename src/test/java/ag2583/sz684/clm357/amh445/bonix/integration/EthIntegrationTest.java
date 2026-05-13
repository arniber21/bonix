package ag2583.sz684.clm357.amh445.bonix.integration;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

public class EthIntegrationTest {
    @Disabled
    @Test
    public void testPA1TestSuite() throws Exception {
        Path projectRoot = Paths.get("").toAbsolutePath();
        Path ethDir = projectRoot.resolve("eth");
        Path ethScript = ethDir.resolve("eth");

        // Run the eth test harness
        ProcessBuilder pb = new ProcessBuilder(
            ethScript.toString(),
            "-compilerpath", projectRoot.toString(),
            "tests/pa1/ethScript"
        );
        pb.directory(ethDir.toFile());
        pb.redirectErrorStream(true);

        Process process = pb.start();

        List<String> output = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.add(line);
                System.out.println(line); // Print for debugging
            }
        }

        int exitCode = process.waitFor();

        String lastLine = output.isEmpty() ? "" : output.getLast();

        // Look for pattern like "ethScript: X out of Y tests succeeded."
        Pattern pattern = Pattern.compile("ethScript: (\\d+) out of (\\d+) tests succeeded\\.");
        Matcher matcher = pattern.matcher(lastLine);

        if (matcher.find()) {
            int passed = Integer.parseInt(matcher.group(1));
            int total = Integer.parseInt(matcher.group(2));

            if (passed < total) {
                fail(String.format("ETH PA1 tests failed: %d/%d tests passed", passed, total));
            }

            System.out.printf("✓ ETH PA1 tests passed: %d/%d%n", passed, total);
        } else {
            fail("Could not parse ETH test results from output");
        }
    }

    @Disabled
    @Test
    public void testPA2TestSuite() throws Exception {
        Path projectRoot = Paths.get("").toAbsolutePath();
        Path ethDir = projectRoot.resolve("eth");
        Path ethScript = ethDir.resolve("eth");

        // Run the eth test harness
        ProcessBuilder pb = new ProcessBuilder(
            ethScript.toString(),
            "-compilerpath", projectRoot.toString(),
            "tests/pa2/ethScript"
        );
        pb.directory(ethDir.toFile());
        pb.redirectErrorStream(true);

        Process process = pb.start();

        List<String> output = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.add(line);
                System.out.println(line); // Print for debugging
            }
        }

        int exitCode = process.waitFor();

        String lastLine = output.isEmpty() ? "" : output.getLast();

        // Look for pattern like "ethScript: X out of Y tests succeeded."
        Pattern pattern = Pattern.compile("ethScript: (\\d+) out of (\\d+) tests succeeded\\.");
        Matcher matcher = pattern.matcher(lastLine);

        if (matcher.find()) {
            int passed = Integer.parseInt(matcher.group(1));
            int total = Integer.parseInt(matcher.group(2));

            if (passed < total) {
                fail(String.format("ETH PA2 tests failed: %d/%d tests passed", passed, total));
            }

            System.out.printf("✓ ETH PA2 tests passed: %d/%d%n", passed, total);
        } else {
            fail("Could not parse ETH test results from output");
        }
    }

    @Disabled
    @Test
    public void testPA3TestSuite() throws Exception {
        Path projectRoot = Paths.get("").toAbsolutePath();
        Path ethDir = projectRoot.resolve("eth");
        Path ethScript = ethDir.resolve("eth");

        // Run the eth test harness
        ProcessBuilder pb = new ProcessBuilder(
            ethScript.toString(),
            "-compilerpath", projectRoot.toString(),
            "tests/pa3/ethScript"
        );
        pb.directory(ethDir.toFile());
        pb.redirectErrorStream(true);

        Process process = pb.start();

        List<String> output = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.add(line);
                System.out.println(line); // Print for debugging
            }
        }

        int exitCode = process.waitFor();

        String lastLine = output.isEmpty() ? "" : output.getLast();

        // Look for pattern like "ethScript: X out of Y tests succeeded."
        Pattern pattern = Pattern.compile("ethScript: (\\d+) out of (\\d+) tests succeeded\\.");
        Matcher matcher = pattern.matcher(lastLine);

        if (matcher.find()) {
            int passed = Integer.parseInt(matcher.group(1));
            int total = Integer.parseInt(matcher.group(2));

            if (passed < total) {
                fail(String.format("ETH PA3 tests failed: %d/%d tests passed", passed, total));
            }

            System.out.printf("✓ ETH PA3 tests passed: %d/%d%n", passed, total);
        } else {
            fail("Could not parse ETH test results from output");
        }
    }

    @Disabled
    @Test
    public void testPA4TestSuite() throws Exception {
        Path projectRoot = Paths.get("").toAbsolutePath();
        Path ethDir = projectRoot.resolve("eth");
        Path ethScript = ethDir.resolve("eth");

        // Run the eth test harness
        ProcessBuilder pb = new ProcessBuilder(
            ethScript.toString(),
            "-compilerpath", projectRoot.toString(),
            "tests/pa4/ethScript"
        );
        pb.directory(ethDir.toFile());
        pb.redirectErrorStream(true);

        Process process = pb.start();

        List<String> output = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                output.add(line);
                System.out.println(line); // Print for debugging
            }
        }

        int exitCode = process.waitFor();

        String lastLine = output.isEmpty() ? "" : output.getLast();

        // Look for pattern like "ethScript: X out of Y tests succeeded."
        Pattern pattern = Pattern.compile("ethScript: (\\d+) out of (\\d+) tests succeeded\\.");
        Matcher matcher = pattern.matcher(lastLine);

        if (matcher.find()) {
            int passed = Integer.parseInt(matcher.group(1));
            int total = Integer.parseInt(matcher.group(2));

            if (passed < total) {
                fail(String.format("ETH PA4 tests failed: %d/%d tests passed", passed, total));
            }

            System.out.printf("✓ ETH PA4 tests passed: %d/%d%n", passed, total);
        } else {
            fail("Could not parse ETH test results from output");
        }
    }
}
