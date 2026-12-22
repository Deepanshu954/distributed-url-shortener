package io.portfolio.urlshortener.events;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import io.portfolio.urlshortener.contracts.ClickEvent;
import io.portfolio.urlshortener.contracts.EventPublisher;
import io.portfolio.urlshortener.contracts.LinkEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Publishes events to Kafka, keyed by short code so the events of one link stay in order.
 * Never blocks a request for longer than {@code max.block.ms} (250 ms), and not at all while the
 * breaker is open: an event that cannot be sent is dropped and counted, the redirect goes on.
 */
@Component
@Primary
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class KafkaEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);
    static final String BREAKER_NAME = "kafka-publisher";

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final MeterRegistry meterRegistry;
    private final CircuitBreaker circuitBreaker;

    public KafkaEventPublisher(KafkaTemplate<String, Object> kafkaTemplate, MeterRegistry meterRegistry, CircuitBreakerRegistry circuitBreakerRegistry) {
        this.kafkaTemplate = kafkaTemplate;
        this.meterRegistry = meterRegistry;
        this.circuitBreaker = circuitBreakerRegistry.circuitBreaker(BREAKER_NAME);
    }

    @Override
    public void publishClick(ClickEvent event) {
        send(KafkaConfig.CLICKS, event.shortCode(), event, event.eventId());
    }

    @Override
    public void publishLinkEvent(LinkEvent event) {
        send(KafkaConfig.LINKS, event.shortCode(), event, event.eventId());
    }

    private void send(String topic, String key, Object event, UUID eventId) {
        try {
            circuitBreaker.executeSupplier(() -> kafkaTemplate.send(topic, key, event))
                    .whenComplete((result, e) -> {
                        if (e == null) {
                            count("ok");
                        } else {
                            count("error");
                            log.error("{} not delivered: {}", topic, eventId, e);
                        }
                    });
        } catch (CallNotPermittedException e) {
            drop(topic, eventId, "circuit breaker open");
        } catch (RuntimeException e) {
            drop(topic, eventId, e.toString());
        }
    }

    private void drop(String topic, UUID eventId, String why) {
        count("error");
        meterRegistry.counter("resilience.fallback.total", "breaker", BREAKER_NAME, "outcome", "fallback").increment();
        log.warn("Kafka publisher degraded, dropping {} event {}: {}", topic, eventId, why);
    }

    private void count(String outcome) {
        meterRegistry.counter("events.publish.total", "outcome", outcome).increment();
    }
}
