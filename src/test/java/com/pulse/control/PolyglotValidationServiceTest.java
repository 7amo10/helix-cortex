package com.pulse.control;

import com.helix.core.polyglot.PolyglotBridge;
import com.helix.core.polyglot.PolyglotContextPool;
import com.pulse.boundary.dto.PolyglotValidationRequest;
import com.pulse.boundary.dto.PolyglotValidationResponse;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolyglotValidationServiceTest {

    private static PolyglotContextPool pool;
    private static PolyglotBridge bridge;
    private static PolyglotValidationService service;

    @BeforeAll
    static void setUpClass() {
        pool = new PolyglotContextPool(2);
        pool.preWarm("js", "python");
        bridge = new PolyglotBridge(pool);
        service = new PolyglotValidationService(bridge);
    }

    @AfterAll
    static void tearDownClass() {
        if (bridge != null) {
            bridge.close();
        }
        if (pool != null) {
            pool.close();
        }
    }

    @Test
    @DisplayName("Valid Python and JavaScript snippets return valid=true and inferred return type")
    void testValidScriptsReturnInferredReturnType() {
        PolyglotValidationResponse pyRes = service.validate(
                new PolyglotValidationRequest("python", "10.25 * 3", 1000L));
        assertThat(pyRes.valid()).isTrue();
        assertThat(pyRes.returnType()).isEqualTo("Double");
        assertThat(pyRes.violation()).isNull();
        assertThat(pyRes.timedOut()).isFalse();

        PolyglotValidationResponse jsRes = service.validate(
                new PolyglotValidationRequest("js", "21 + 21", null));
        assertThat(jsRes.valid()).isTrue();
        assertThat(jsRes.returnType()).isEqualTo("Integer");
        assertThat(jsRes.violation()).isNull();
        assertThat(jsRes.timedOut()).isFalse();
    }

    @Test
    @DisplayName("Sandbox violation (import os) returns valid=false, timedOut=false, and diagnostic")
    void testSandboxViolationDetected() {
        PolyglotValidationResponse response = service.validate(
                new PolyglotValidationRequest("python", "import os\nos.listdir('/')", 1000L));

        assertThat(response.valid()).isFalse();
        assertThat(response.timedOut()).isFalse();
        assertThat(response.returnType()).isNull();
        assertThat(response.violation()).contains("import os");
    }

    @Test
    @DisplayName("Infinite loop exceeding timeoutMs returns valid=false and timedOut=true")
    void testTimeoutDetection() {
        PolyglotValidationResponse response = service.validate(
                new PolyglotValidationRequest("js", "while (true) {}", 100L));

        assertThat(response.valid()).isFalse();
        assertThat(response.timedOut()).isTrue();
        assertThat(response.returnType()).isNull();
        assertThat(response.violation()).isNotBlank();
    }

    @Test
    @DisplayName("Unsupported language or malformed request throws IllegalArgumentException")
    void testUnsupportedLanguageAndInvalidInput() {
        assertThatThrownBy(() -> service.validate(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.validate(new PolyglotValidationRequest("lua", "return 1", 500L)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.validate(new PolyglotValidationRequest("python", "  ", 500L)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.validate(new PolyglotValidationRequest("js", "1+1", 0L)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
