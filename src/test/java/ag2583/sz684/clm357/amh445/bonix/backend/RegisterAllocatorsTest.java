package ag2583.sz684.clm357.amh445.bonix.backend;

import static org.assertj.core.api.Assertions.assertThat;

import ag2583.sz684.clm357.amh445.bonix.backend.regalloc.GraphColoringRegAlloc;

import org.junit.jupiter.api.Test;

class RegisterAllocatorsTest {

    @Test
    void registryContainsBuiltInProviders() {
        assertThat(RegisterAllocators.names()).contains("spillall", "graph");
    }

    @Test
    void byName_returnsRegisteredProvider() {
        var p = RegisterAllocators.byName("graph");
        assertThat(p.isPresent()).isTrue();
        assertThat(p.iterator().next().create()).isInstanceOf(GraphColoringRegAlloc.class);
    }

    @Test
    void byName_unknownReturnsNone() {
        assertThat(RegisterAllocators.byName("does-not-exist").isPresent()).isFalse();
    }

    @Test
    void byNameOrDefault_unknownFallsBack() {
        var p = RegisterAllocators.byNameOrDefault("does-not-exist");
        assertThat(p.create()).isInstanceOf(GraphColoringRegAlloc.class);
    }

    @Test
    void defaultProviderIsGraphColoring() {
        assertThat(RegisterAllocators.defaultProvider().create())
                .isInstanceOf(GraphColoringRegAlloc.class);
    }

    @Test
    void fromSystemProperty_picksGraphByDefault() {
        // The test JVM may have bonix.regalloc set; restore it after the test.
        String prev = System.getProperty(RegisterAllocators.SYSTEM_PROPERTY);
        try {
            System.clearProperty(RegisterAllocators.SYSTEM_PROPERTY);
            assertThat(RegisterAllocators.fromSystemProperty().name()).isEqualTo("graph");
        } finally {
            if (prev != null) System.setProperty(RegisterAllocators.SYSTEM_PROPERTY, prev);
        }
    }

    @Test
    void fromSystemProperty_respectsExplicitSpillAllValue() {
        String prev = System.getProperty(RegisterAllocators.SYSTEM_PROPERTY);
        try {
            System.setProperty(RegisterAllocators.SYSTEM_PROPERTY, "spillall");
            assertThat(RegisterAllocators.fromSystemProperty().name()).isEqualTo("spillall");
        } finally {
            if (prev == null) System.clearProperty(RegisterAllocators.SYSTEM_PROPERTY);
            else System.setProperty(RegisterAllocators.SYSTEM_PROPERTY, prev);
        }
    }

    @Test
    void allProvidersHaveDescriptions() {
        for (var p : RegisterAllocators.all()) {
            assertThat(p.description()).isNotBlank();
            assertThat(p.name()).isNotBlank();
        }
    }
}
