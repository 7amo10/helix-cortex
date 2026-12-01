package com.pulse.boundary;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.helix.core.RuleCompiler;
import com.pulse.boundary.dto.RuntimeProfileResponse;
import com.pulse.boundary.filter.Secured;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RuntimeProfileResourceTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    @DisplayName("GET /runtime/profile returns JVM distribution by default and serializes cleanly")
    void testJvmProfileResponseAndSerialization() throws Exception {
        String prevProfile = System.getProperty(RuleCompiler.EXECUTION_PROFILE_PROPERTY);
        String prevImageCode = System.getProperty("org.graalvm.nativeimage.imagecode");
        try {
            System.clearProperty(RuleCompiler.EXECUTION_PROFILE_PROPERTY);
            System.clearProperty("org.graalvm.nativeimage.imagecode");

            RuntimeProfileResource resource = new RuntimeProfileResource(List.of("python", "js"));
            long start = System.nanoTime();
            Response response = resource.getProfile();
            long elapsedMs = (System.nanoTime() - start) / 1_000_000L;

            assertThat(response.getStatus()).isEqualTo(200);
            assertThat(elapsedMs).isLessThan(5L);

            RuntimeProfileResponse body = (RuntimeProfileResponse) response.getEntity();
            assertThat(body.distribution()).isEqualTo("jvm");
            assertThat(body.polyglotEnabled()).isTrue();
            assertThat(body.enabledGuestLanguages()).containsExactly("python", "js");
            assertThat(body.jvmVersion()).isNotBlank();
            assertThat(body.graalvmVersion()).isNotBlank();

            String json = MAPPER.writeValueAsString(body);
            assertThat(json).contains("\"distribution\":\"jvm\"");
            assertThat(json).contains("\"polyglotEnabled\":true");
            assertThat(json).contains("\"enabledGuestLanguages\":[\"python\",\"js\"]");
        } finally {
            restoreProperty(RuleCompiler.EXECUTION_PROFILE_PROPERTY, prevProfile);
            restoreProperty("org.graalvm.nativeimage.imagecode", prevImageCode);
        }
    }

    @Test
    @DisplayName("GET /runtime/profile reports native distribution when helix.execution.profile=native")
    void testNativeProfileResponseAndSerialization() throws Exception {
        String prevProfile = System.getProperty(RuleCompiler.EXECUTION_PROFILE_PROPERTY);
        String prevGraalVer = System.getProperty("org.graalvm.version");
        try {
            System.setProperty(RuleCompiler.EXECUTION_PROFILE_PROPERTY, RuleCompiler.NATIVE_PROFILE);
            System.setProperty("org.graalvm.version", "23.1.2");

            RuntimeProfileResource resource = new RuntimeProfileResource(List.of());
            Response response = resource.getProfile();

            assertThat(response.getStatus()).isEqualTo(200);
            RuntimeProfileResponse body = (RuntimeProfileResponse) response.getEntity();
            assertThat(body.distribution()).isEqualTo("native");
            assertThat(body.graalvmVersion()).isEqualTo("23.1.2");
            assertThat(body.polyglotEnabled()).isFalse();
            assertThat(body.enabledGuestLanguages()).isEmpty();

            String json = MAPPER.writeValueAsString(body);
            assertThat(json).contains("\"distribution\":\"native\"");
            assertThat(json).contains("\"graalvmVersion\":\"23.1.2\"");
            assertThat(json).contains("\"polyglotEnabled\":false");
        } finally {
            restoreProperty(RuleCompiler.EXECUTION_PROFILE_PROPERTY, prevProfile);
            restoreProperty("org.graalvm.version", prevGraalVer);
        }
    }

    @Test
    @DisplayName("GET /runtime/profile is unauthenticated and auto-detects installed polyglot languages")
    void testUnauthenticatedAndAutoDetection() {
        assertThat(RuntimeProfileResource.class.isAnnotationPresent(Secured.class)).isFalse();
        assertThat(RuntimeProfileResource.class.isAnnotationPresent(RolesAllowed.class)).isFalse();

        RuntimeProfileResource resource = new RuntimeProfileResource();
        Response first = resource.getProfile();
        assertThat(first.getStatus()).isEqualTo(200);
        RuntimeProfileResponse body = (RuntimeProfileResponse) first.getEntity();
        assertThat(body.polyglotEnabled()).isTrue();
        assertThat(body.enabledGuestLanguages()).contains("python", "js");

        // Cached subsequent calls must respond in < 5 ms
        long start = System.nanoTime();
        Response second = resource.getProfile();
        long elapsedMs = (System.nanoTime() - start) / 1_000_000L;
        assertThat(second.getStatus()).isEqualTo(200);
        assertThat(elapsedMs).isLessThan(5L);
    }

    private static void restoreProperty(String key, String previousValue) {
        if (previousValue == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, previousValue);
        }
    }
}
