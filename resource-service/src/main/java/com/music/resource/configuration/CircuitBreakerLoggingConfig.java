package com.music.resource.configuration;

import org.springframework.context.annotation.Configuration;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Logs the life cycle of every circuit breaker, so the demo can show it by traceId:
 * calls that still reach the service, the transition to OPEN, calls that are rejected without
 * reaching the service, then HALF_OPEN and CLOSED.
 * Lines are tagged with "[CB name]" to be easy to grep.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class CircuitBreakerLoggingConfig {

    private final CircuitBreakerRegistry registry;

    @PostConstruct
    void registerLogging() {
        registry.getAllCircuitBreakers().forEach(CircuitBreakerLoggingConfig::logEvents);
        registry.getEventPublisher().onEntryAdded(event -> logEvents(event.getAddedEntry()));
    }

    private static void logEvents(CircuitBreaker cb) {
        var events = cb.getEventPublisher();
        events.onSuccess(e -> log.info("[CB {}] call to the service succeeded, state={}",
                e.getCircuitBreakerName(), cb.getState()));
        events.onError(e -> log.warn("[CB {}] call to the service failed ({}), state={}, failureRate={}%",
                e.getCircuitBreakerName(), e.getThrowable().toString(), cb.getState(),
                cb.getMetrics().getFailureRate()));
        events.onCallNotPermitted(e -> log.warn("[CB {}] call REJECTED, the service is not called, state={}",
                e.getCircuitBreakerName(), cb.getState()));
        events.onStateTransition(e -> log.warn("[CB {}] STATE CHANGE {} -> {}",
                e.getCircuitBreakerName(),
                e.getStateTransition().getFromState(), e.getStateTransition().getToState()));
    }

}
