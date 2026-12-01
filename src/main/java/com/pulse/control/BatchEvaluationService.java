package com.pulse.control;

import com.helix.api.CompiledRule;
import com.helix.api.ExecutionContext;
import com.helix.api.RuleEngine;
import com.helix.core.batch.BatchDispatcher;
import com.pulse.boundary.dto.BatchCapabilitiesResponse;
import com.pulse.boundary.dto.SIMDBatchRequest;
import com.pulse.boundary.dto.SIMDBatchResponse;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityNotFoundException;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Control service coordinating SIMD-accelerated batch rule evaluation and hardware
 * capability reporting via the Helix engine's {@link BatchDispatcher}.
 */
@ApplicationScoped
public class BatchEvaluationService {

    public static final int DEFAULT_BATCH_SIZE = 200;

    @Inject
    private RuleEngine ruleEngine;

    @Inject
    private BatchDispatcher batchDispatcher;

    @Inject
    @ConfigProperty(name = "helix.cortex.batch.size", defaultValue = "200")
    private int configuredBatchSize = DEFAULT_BATCH_SIZE;

    private final ConcurrentMap<String, CompiledRule> registeredRules = new ConcurrentHashMap<>();

    public BatchEvaluationService() {
    }

    public BatchEvaluationService(RuleEngine ruleEngine) {
        this(ruleEngine, new BatchDispatcher(), DEFAULT_BATCH_SIZE);
    }

    public BatchEvaluationService(RuleEngine ruleEngine, BatchDispatcher batchDispatcher, int configuredBatchSize) {
        this.ruleEngine = ruleEngine;
        this.batchDispatcher = Objects.requireNonNull(batchDispatcher, "batchDispatcher cannot be null");
        this.configuredBatchSize = configuredBatchSize > 0 ? configuredBatchSize : DEFAULT_BATCH_SIZE;
    }

    /**
     * Registers a {@link CompiledRule} for lookup by {@link SIMDBatchRequest}.
     *
     * @param compiledRule compiled rule instance
     */
    public void registerRule(CompiledRule compiledRule) {
        if (compiledRule == null || compiledRule.getName() == null) {
            return;
        }
        registeredRules.put(compiledRule.getName(), compiledRule);
        if (compiledRule.getVersion() != null && !compiledRule.getVersion().isBlank()) {
            registeredRules.put(key(compiledRule.getName(), compiledRule.getVersion()), compiledRule);
        }
    }

    /**
     * Reports host worker Panama Vector API SIMD hardware capabilities and batch configuration.
     *
     * @return {@link BatchCapabilitiesResponse}
     */
    public BatchCapabilitiesResponse getCapabilities() {
        boolean simdEnabled = BatchDispatcher.isSimdCapable();
        int laneCount = BatchDispatcher.getSimdLaneCount();
        String vectorSpecies = simdEnabled
                ? "DoubleVector[" + laneCount + " lanes / " + (laneCount * 64) + "-bit]"
                : "NONE";
        return new BatchCapabilitiesResponse(simdEnabled, vectorSpecies, laneCount, configuredBatchSize);
    }

    /**
     * Evaluates a {@link SIMDBatchRequest} against the resolved compiled rule via {@link BatchDispatcher}.
     *
     * @param request batch evaluation request
     * @return {@link SIMDBatchResponse} containing boolean results, timing, and execution mode
     */
    public SIMDBatchResponse evaluateBatch(SIMDBatchRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("SIMDBatchRequest cannot be null");
        }
        if (request.ruleName() == null || request.ruleName().isBlank()) {
            throw new IllegalArgumentException("ruleName cannot be null or blank");
        }
        if (request.contexts() == null) {
            throw new IllegalArgumentException("contexts cannot be null");
        }

        CompiledRule compiledRule = resolveCompiledRule(request.ruleName(), request.ruleVersion());

        if (request.contexts().isEmpty()) {
            return new SIMDBatchResponse(new boolean[0], 0L, "scalar");
        }

        List<ExecutionContext> contexts = request.contexts().stream()
                .map(vars -> new ExecutionContext(vars != null ? vars : Collections.emptyMap()))
                .toList();

        BatchDispatcher.DispatchResult dispatchResult = evaluateCompiledRule(compiledRule, contexts);
        String mode = dispatchResult.evaluationMode().name().toLowerCase(Locale.ROOT);
        return new SIMDBatchResponse(dispatchResult.results(), dispatchResult.executionTimeNanos(), mode);
    }

    /**
     * Evaluates a pre-resolved {@link CompiledRule} against a list of {@link ExecutionContext}s
     * via {@link BatchDispatcher}.
     *
     * @param compiledRule compiled rule
     * @param contexts     input contexts
     * @return {@link BatchDispatcher.DispatchResult}
     */
    public BatchDispatcher.DispatchResult evaluateCompiledRule(CompiledRule compiledRule, List<ExecutionContext> contexts) {
        Objects.requireNonNull(compiledRule, "compiledRule cannot be null");
        BatchDispatcher dispatcher = getOrCreateDispatcher();
        return dispatcher.dispatch(compiledRule, contexts != null ? contexts : List.of());
    }

    private CompiledRule resolveCompiledRule(String ruleName, String ruleVersion) {
        if (ruleVersion != null && !ruleVersion.isBlank()) {
            CompiledRule exact = registeredRules.get(key(ruleName, ruleVersion));
            if (exact != null) {
                return exact;
            }
        }
        CompiledRule byName = registeredRules.get(ruleName);
        if (byName != null) {
            return byName;
        }
        throw new EntityNotFoundException("CompiledRule not found for name='" + ruleName
                + (ruleVersion != null && !ruleVersion.isBlank() ? "', version='" + ruleVersion + "'" : "'"));
    }

    private BatchDispatcher getOrCreateDispatcher() {
        if (this.batchDispatcher == null) {
            this.batchDispatcher = new BatchDispatcher();
        }
        return this.batchDispatcher;
    }

    private static String key(String name, String version) {
        return name + ":" + version;
    }
}
