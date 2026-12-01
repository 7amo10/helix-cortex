package com.pulse.control;

import com.helix.api.CompiledRule;
import com.helix.api.ExecutionContext;
import com.helix.api.ExecutionResult;
import com.helix.api.RuleEngine;
import com.helix.core.batch.BatchDispatcher;
import com.pulse.boundary.dto.BatchCapabilitiesResponse;
import com.pulse.boundary.dto.SIMDBatchRequest;
import com.pulse.boundary.dto.SIMDBatchResponse;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BatchEvaluationServiceTest {

    @Mock
    private RuleEngine ruleEngine;

    @Mock
    private BatchDispatcher batchDispatcher;

    @Test
    @DisplayName("getCapabilities returns accurate SIMD hardware metadata and configured batch size")
    void testGetCapabilities() {
        BatchEvaluationService service = new BatchEvaluationService(ruleEngine, batchDispatcher, 256);

        BatchCapabilitiesResponse capabilities = service.getCapabilities();
        assertThat(capabilities).isNotNull();
        assertThat(capabilities.simdEnabled()).isEqualTo(BatchDispatcher.isSimdCapable());
        assertThat(capabilities.laneCount()).isEqualTo(BatchDispatcher.getSimdLaneCount());
        assertThat(capabilities.batchSizeConfiguration()).isEqualTo(256);
        assertThat(capabilities.vectorSpecies()).isNotBlank();
    }

    @Test
    @DisplayName("evaluateBatch delegates to BatchDispatcher and returns SIMDBatchResponse")
    void testEvaluateBatchSuccess() {
        BatchEvaluationService service = new BatchEvaluationService(ruleEngine, batchDispatcher, 200);
        CompiledRule rule = new StubCompiledRule("HighValueRule", "1.0.0");
        service.registerRule(rule);

        BatchDispatcher.DispatchResult dispatchResult = new BatchDispatcher.DispatchResult(
                new boolean[]{true, false, true},
                List.of(),
                BatchDispatcher.EvaluationMode.SIMD,
                12_500L
        );
        when(batchDispatcher.dispatch(any(CompiledRule.class), anyList())).thenReturn(dispatchResult);

        SIMDBatchRequest request = new SIMDBatchRequest(
                "HighValueRule",
                "1.0.0",
                List.of(
                        Map.of("amount", 1500.0),
                        Map.of("amount", 50.0),
                        Map.of("amount", 2500.0)
                )
        );

        SIMDBatchResponse response = service.evaluateBatch(request);

        assertThat(response.results()).containsExactly(true, false, true);
        assertThat(response.executionTimeNanos()).isEqualTo(12_500L);
        assertThat(response.evaluationMode()).isEqualTo("simd");
        verify(batchDispatcher).dispatch(any(CompiledRule.class), anyList());
    }

    @Test
    @DisplayName("evaluateBatch returns empty scalar response when contexts list is empty")
    void testEvaluateBatchEmptyContexts() {
        BatchEvaluationService service = new BatchEvaluationService(ruleEngine, batchDispatcher, 200);
        service.registerRule(new StubCompiledRule("EmptyBatchRule", "1.0.0"));

        SIMDBatchResponse response = service.evaluateBatch(
                new SIMDBatchRequest("EmptyBatchRule", "1.0.0", List.of()));

        assertThat(response.results()).isEmpty();
        assertThat(response.evaluationMode()).isEqualTo("scalar");
        assertThat(response.executionTimeNanos()).isZero();
    }

    @Test
    @DisplayName("evaluateBatch throws IllegalArgumentException on invalid request and EntityNotFoundException on missing rule")
    void testEvaluateBatchErrorCases() {
        BatchEvaluationService service = new BatchEvaluationService(ruleEngine, batchDispatcher, 200);

        assertThatThrownBy(() -> service.evaluateBatch(null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.evaluateBatch(new SIMDBatchRequest(" ", "1.0.0", List.of())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.evaluateBatch(new SIMDBatchRequest("RuleA", "1.0.0", null)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.evaluateBatch(
                new SIMDBatchRequest("UnknownRule", "1.0.0", List.of(Map.of("x", 1)))))
                .isInstanceOf(EntityNotFoundException.class);
    }

    private record StubCompiledRule(String name, String version) implements CompiledRule {
        @Override
        public String getName() {
            return name;
        }

        @Override
        public String getVersion() {
            return version;
        }

        @Override
        public ExecutionResult execute(ExecutionContext context) {
            return ExecutionResult.success(Boolean.TRUE, 100L);
        }
    }
}
