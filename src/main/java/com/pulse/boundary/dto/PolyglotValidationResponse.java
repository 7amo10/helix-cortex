package com.pulse.boundary.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Response payload reporting the outcome of sandboxed polyglot script validation.
 *
 * @param valid      {@code true} if the script compiled and executed cleanly within sandbox/time limits
 * @param returnType simple Java type name inferred from the guest return value when valid
 * @param violation  diagnostic message when a sandbox violation, syntax error, or timeout occurs
 * @param timedOut   {@code true} if execution exceeded the configured CPU/wall-clock timeout
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PolyglotValidationResponse(
        boolean valid,
        String returnType,
        String violation,
        boolean timedOut
) {
}
