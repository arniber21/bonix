package ag2583.sz684.clm357.amh445.bonix.integration;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@Tag(MacAsmSupport.MAC_ASM_TAG)
@EnabledOnOs(OS.MAC)
public class AsmMacEndToEndTest {

    private static MacAsmSupport support;

    @BeforeAll
    static void verifyMacRuntime() throws Exception {
        support = MacAsmSupport.discover();
        support.verifyMacRuntime();
    }

    static Stream<DockerAsmSupport.AsmCase> positiveCases() throws Exception {
        return DockerAsmSupport.allPositiveCases();
    }

    @ParameterizedTest(name = "mac asm: {0}")
    @MethodSource("positiveCases")
    @Timeout(value = 5, unit = TimeUnit.MINUTES)
    void macAsmExecutionMatchesExpected(DockerAsmSupport.AsmCase asmCase)
        throws Exception {
        var execution = support.compileAndRun(asmCase);
        String expected = TestResources.readNormalized(asmCase.expectedPath());

        assertThat(execution.compiler().assemblyPath().isPresent())
            .as("Compiler should emit assembly for %s%n%s",
                asmCase, execution.compiler().describe())
            .isTrue();
        assertThat(execution.linkerInvocation().exitCode())
            .as("Native link should succeed for %s%ncompiler:%n%s%nlinker:%n%s%nworkDir=%s",
                asmCase,
                execution.compiler().describe(),
                execution.linkerInvocation().describe(),
                execution.workDir())
            .isEqualTo(0);
        assertThat(execution.programInvocation().exitCode())
            .as("Program execution should succeed for %s%nstdout:%n%s%nstderr:%n%s%nworkDir=%s",
                asmCase,
                execution.programInvocation().stdout(),
                execution.programInvocation().stderr(),
                execution.workDir())
            .isEqualTo(0);
        assertThat(execution.programInvocation().stderr())
            .as("Program stderr should be empty for %s%nworkDir=%s",
                asmCase, execution.workDir())
            .isEmpty();
        assertThat(execution.programInvocation().stdout()).isEqualTo(expected);
    }
}
