package ag2583.sz684.clm357.amh445.bonix.integration;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.TestResources;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@Tag(DockerAsmSupport.DOCKER_ASM_TAG)
public class AsmDockerEndToEndCliTest {

    private static DockerAsmSupport support;

    @BeforeAll
    static void verifyDocker() throws Exception {
        support = DockerAsmSupport.discover();
        support.verifyDockerEnvironment();
    }

    static Stream<DockerAsmSupport.AsmCase> positiveCases() throws Exception {
        return DockerAsmSupport.allPositiveCases();
    }

    @ParameterizedTest(name = "docker asm: {0}")
    @MethodSource("positiveCases")
    @Timeout(value = 180, unit = TimeUnit.SECONDS)
    void dockerAsmExecutionMatchesExpected(DockerAsmSupport.AsmCase asmCase)
        throws Exception {
        var execution = support.compileAndRun(asmCase);
        String expected = TestResources.readNormalized(asmCase.expectedPath());

        assertThat(execution.compiler().assemblyPath().isPresent())
            .as("Compiler should emit assembly for %s%n%s",
                asmCase, execution.compiler().describe())
            .isTrue();
        assertThat(execution.dockerInvocation().exitCode())
            .as("Docker link-and-run should succeed for %s%ncompiler:%n%s%ndocker:%n%s%nlinker:%n%s%nworkDir=%s",
                asmCase,
                execution.compiler().describe(),
                execution.dockerInvocation().describe(),
                execution.linkerOutput(),
                execution.workDir())
            .isEqualTo(0);
        assertThat(execution.programStderr())
            .as("Program stderr should be empty for %s%nworkDir=%s",
                asmCase, execution.workDir())
            .isEmpty();
        assertThat(execution.programStdout()).isEqualTo(expected);
    }
}
