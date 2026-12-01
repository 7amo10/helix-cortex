package com.pulse.boundary.dto;

import java.util.List;

/**
 * Response payload reporting the active Helix runtime distribution mode ({@code jvm} or {@code native}),
 * GraalVM version, polyglot guest language capabilities, and JVM version.
 *
 * @param distribution          active execution distribution ({@code "jvm"} or {@code "native"})
 * @param graalvmVersion        GraalVM runtime version string, or {@code "n/a"} on standard HotSpot JVMs
 * @param polyglotEnabled       {@code true} if at least one Truffle guest language runtime is available
 * @param enabledGuestLanguages sorted list of installed Truffle guest language IDs (e.g. {@code python}, {@code js})
 * @param jvmVersion            full JVM runtime version string
 */
public record RuntimeProfileResponse(
        String distribution,
        String graalvmVersion,
        boolean polyglotEnabled,
        List<String> enabledGuestLanguages,
        String jvmVersion
) {
}
