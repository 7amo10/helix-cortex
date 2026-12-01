package com.pulse.boundary.dto;

import java.util.List;
import java.util.Map;

/**
 * Request payload for SIMD-accelerated batch rule evaluation.
 *
 * @param ruleName    target compiled rule name
 * @param ruleVersion optional rule version (defaults to latest cached version if blank)
 * @param contexts    list of variable maps representing each input context in the batch
 */
public record SIMDBatchRequest(
        String ruleName,
        String ruleVersion,
        List<Map<String, Object>> contexts
) {
}
