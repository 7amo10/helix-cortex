package com.pulse.boundary;

import com.helix.core.RuleCompiler;
import com.helix.core.polyglot.PolyglotContextPool;
import com.pulse.boundary.dto.RuntimeProfileResponse;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Unauthenticated REST boundary under {@code /api/v1/runtime/profile} reporting
 * active distribution mode ({@code jvm} vs {@code native}), GraalVM version,
 * and available Truffle polyglot guest languages.
 */
@Path("/runtime")
@Tag(name = "runtime", description = "Runtime distribution profile and polyglot capability inspection")
@ApplicationScoped
@Produces(MediaType.APPLICATION_JSON)
public class RuntimeProfileResource {

    private static final List<String> CANDIDATE_LANGUAGES = List.of("python", "js", "ruby");

    private volatile List<String> cachedGuestLanguages;

    public RuntimeProfileResource() {
    }

    public RuntimeProfileResource(List<String> cachedGuestLanguages) {
        this.cachedGuestLanguages = cachedGuestLanguages != null ? List.copyOf(cachedGuestLanguages) : List.of();
    }

    @GET
    @Path("/profile")
    @Operation(
            summary = "Get active runtime distribution profile",
            description = "Returns distribution mode (jvm or native), GraalVM version, polyglot guest languages, and JVM version"
    )
    @APIResponse(responseCode = "200", description = "Runtime profile metadata returned")
    public Response getProfile() {
        String distribution = resolveDistribution();
        String graalvmVersion = resolveGraalVmVersion();
        List<String> languages = resolveEnabledGuestLanguages();
        boolean polyglotEnabled = !languages.isEmpty();
        String jvmVersion = resolveJvmVersion();

        RuntimeProfileResponse payload = new RuntimeProfileResponse(
                distribution,
                graalvmVersion,
                polyglotEnabled,
                languages,
                jvmVersion
        );
        return Response.ok(payload).build();
    }

    static String resolveDistribution() {
        return RuleCompiler.isNativeProfileActive() ? "native" : "jvm";
    }

    static String resolveGraalVmVersion() {
        String graalProp = System.getProperty("org.graalvm.version");
        if (graalProp != null && !graalProp.isBlank()) {
            return graalProp.trim();
        }
        String vendorVersion = System.getProperty("java.vendor.version", "");
        if (vendorVersion.toLowerCase(Locale.ROOT).contains("graal")) {
            return vendorVersion.trim();
        }
        String vmVersion = System.getProperty("java.vm.version", "");
        if (vmVersion.toLowerCase(Locale.ROOT).contains("graal")) {
            return vmVersion.trim();
        }
        return "n/a";
    }

    static String resolveJvmVersion() {
        String runtimeVersion = System.getProperty("java.runtime.version");
        if (runtimeVersion != null && !runtimeVersion.isBlank()) {
            return runtimeVersion;
        }
        return System.getProperty("java.version", "unknown");
    }

    private List<String> resolveEnabledGuestLanguages() {
        List<String> cached = this.cachedGuestLanguages;
        if (cached != null) {
            return cached;
        }
        synchronized (this) {
            if (this.cachedGuestLanguages != null) {
                return this.cachedGuestLanguages;
            }
            List<String> detected = new ArrayList<>();
            try (PolyglotContextPool pool = new PolyglotContextPool(1)) {
                for (String lang : CANDIDATE_LANGUAGES) {
                    if (pool.isLanguageAvailable(lang)) {
                        detected.add(lang);
                    }
                }
            } catch (Throwable ignored) {
                // Polyglot runtime not available in minimal native image
            }
            this.cachedGuestLanguages = List.copyOf(detected);
            return this.cachedGuestLanguages;
        }
    }
}
