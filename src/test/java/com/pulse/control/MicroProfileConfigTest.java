package com.pulse.control;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class MicroProfileConfigTest {

    @Test
    @DisplayName("microprofile-config.properties defines Phase 5 SIMD, batch, and polyglot defaults")
    void testPhase5MicroProfileConfigDefaults() throws Exception {
        Properties props = new Properties();
        try (InputStream in = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream("META-INF/microprofile-config.properties")) {
            assertThat(in).as("META-INF/microprofile-config.properties must exist on classpath").isNotNull();
            props.load(in);
        }

        assertThat(props.getProperty("helix.batch.max-batch-size")).isEqualTo("500");
        assertThat(props.getProperty("helix.simd.enabled")).isEqualTo("true");
        assertThat(props.getProperty("helix.polyglot.enabled")).isEqualTo("false");
        assertThat(props.getProperty("helix.polyglot.pool.size")).isEqualTo("4");
        assertThat(props.getProperty("helix.polyglot.timeout.ms")).isEqualTo("500");
    }

    @Test
    @DisplayName("docker-compose.yml configures HELIX_DISTRIBUTION with jvm default and native entrypoint docs")
    void testDockerComposeHelixDistributionConfig() throws Exception {
        Path composePath = Path.of("docker-compose.yml");
        assertThat(Files.exists(composePath)).isTrue();

        String content = Files.readString(composePath);
        assertThat(content).contains("HELIX_DISTRIBUTION: ${HELIX_DISTRIBUTION:-jvm}");
        assertThat(content).contains("helix-native");
    }
}
