package com.pulse.boundary.dto;

/**
 * Response payload describing the host worker's Panama Vector API SIMD capabilities
 * and batch sizing configuration.
 *
 * @param simdEnabled            {@code true} if hardware SIMD vectorization is supported and active
 * @param vectorSpecies          preferred double vector species name (or {@code "NONE"} when unavailable)
 * @param laneCount              number of double-precision lanes per SIMD vector
 * @param batchSizeConfiguration configured target batch size for SIMD dispatch
 */
public record BatchCapabilitiesResponse(
        boolean simdEnabled,
        String vectorSpecies,
        int laneCount,
        int batchSizeConfiguration
) {
}
