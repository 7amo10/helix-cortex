package com.pulse.control;

import com.helix.core.polyglot.PolyglotBridge;
import com.helix.core.polyglot.PolyglotContextPool;
import com.helix.core.polyglot.PolyglotSandboxViolationException;
import com.pulse.boundary.dto.PolyglotValidationRequest;
import com.pulse.boundary.dto.PolyglotValidationResponse;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * Control service validating Truffle guest-language snippets inside an isolated
 * {@link PolyglotBridge} sandbox without host bindings.
 */
@ApplicationScoped
public class PolyglotValidationService {

    public static final long DEFAULT_TIMEOUT_MS = 2_000L;

    @Inject
    private PolyglotBridge polyglotBridge;

    public PolyglotValidationService() {
    }

    public PolyglotValidationService(PolyglotBridge polyglotBridge) {
        this.polyglotBridge = Objects.requireNonNull(polyglotBridge, "polyglotBridge cannot be null");
    }

    /**
     * Validates a guest-language script snippet in an isolated Truffle context without bindings.
     *
     * @param request validation request containing language, sourceCode, and optional timeoutMs
     * @return {@link PolyglotValidationResponse} describing validity, inferred return type, or violation/timeout
     * @throws IllegalArgumentException if the request is malformed or specifies an unsupported language
     */
    public PolyglotValidationResponse validate(PolyglotValidationRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("PolyglotValidationRequest cannot be null");
        }
        String normalizedLanguage = PolyglotContextPool.normalizeLanguage(request.language());
        if (request.sourceCode() == null || request.sourceCode().isBlank()) {
            throw new IllegalArgumentException("sourceCode cannot be null or blank");
        }
        long timeoutMs = request.timeoutMs() != null ? request.timeoutMs() : DEFAULT_TIMEOUT_MS;
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("timeoutMs must be > 0, got " + timeoutMs);
        }

        PolyglotBridge bridge = getOrCreateBridge();
        try {
            Object result = bridge.evaluate(
                    normalizedLanguage,
                    request.sourceCode(),
                    Map.of(),
                    Duration.ofMillis(timeoutMs));
            String returnType = result != null ? result.getClass().getSimpleName() : "null";
            return new PolyglotValidationResponse(true, returnType, null, false);
        } catch (PolyglotSandboxViolationException violation) {
            boolean timedOut = "RESOURCE_LIMIT".equals(violation.getViolationCategory());
            return new PolyglotValidationResponse(false, null, violation.getMessage(), timedOut);
        } catch (IllegalArgumentException syntaxOrEvalError) {
            return new PolyglotValidationResponse(false, null, syntaxOrEvalError.getMessage(), false);
        }
    }

    private PolyglotBridge getOrCreateBridge() {
        if (this.polyglotBridge == null) {
            this.polyglotBridge = new PolyglotBridge();
        }
        return this.polyglotBridge;
    }
}
