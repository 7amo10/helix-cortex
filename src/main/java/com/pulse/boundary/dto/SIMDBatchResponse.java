package com.pulse.boundary.dto;

/**
 * Response payload returning boolean evaluation results, timing, and dispatch mode
 * ({@code "simd"} or {@code "scalar"}) for a batch evaluation request.
 *
 * @param results            boolean evaluation result per input context
 * @param executionTimeNanos total batch execution time in nanoseconds
 * @param evaluationMode     execution path used ({@code "simd"} or {@code "scalar"})
 */
public record SIMDBatchResponse(
        boolean[] results,
        long executionTimeNanos,
        String evaluationMode
) {
}
