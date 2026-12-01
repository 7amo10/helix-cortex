package com.pulse.boundary.dto;

/**
 * Request payload for validating a Truffle polyglot guest-language script snippet
 * prior to embedding it in a Helix rule definition.
 *
 * @param language   guest language identifier ({@code python}, {@code js}, {@code ruby})
 * @param sourceCode guest-language source snippet to validate
 * @param timeoutMs  optional execution timeout in milliseconds (defaults to 2000 ms)
 */
public record PolyglotValidationRequest(
        String language,
        String sourceCode,
        Long timeoutMs
) {
}
