package io.portfolio.urlshortener.events;

import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.kafka.autoconfigure.KafkaProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.springframework.kafka.support.serializer.DelegatingByTypeSerializer;
import org.springframework.kafka.support.serializer.JacksonJsonSerializer;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Topics, and what happens to a message that cannot be processed: a temporary failure (the
 * analytics database is down) is retried for about 25 seconds; a message that still fails, or that
 * is not valid JSON at all, moves to {@code <topic>.DLT} so the ones behind it can continue.
 */
@Configuration
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class KafkaConfig implements DisposableBean {

    static final String CLICKS = "click-events";
    static final String LINKS = "link-events";
    static final String DEAD_LETTER_SUFFIX = ".DLT";
    private static final int PARTITIONS = 6;

    private static final Logger log = LoggerFactory.getLogger(KafkaConfig.class);

    private DefaultKafkaProducerFactory<String, Object> deadLetterProducers;

    @Bean
    public KafkaAdmin.NewTopics topics() {
        return new KafkaAdmin.NewTopics(
                topic(CLICKS), topic(LINKS), topic(CLICKS + DEAD_LETTER_SUFFIX), topic(LINKS + DEAD_LETTER_SUFFIX));
    }

    private static NewTopic topic(String name) {
        return TopicBuilder.name(name).partitions(PARTITIONS).replicas(1).build();
    }

    /** Spring Boot installs this as the error handler of every {@code @KafkaListener}. */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler(KafkaProperties properties, MeterRegistry meters) {
        // Its own producer: a message that was not JSON must be forwarded as the bytes it was.
        Map<Class<?>, org.apache.kafka.common.serialization.Serializer<?>> serializers = new LinkedHashMap<>();
        serializers.put(byte[].class, new ByteArraySerializer());
        serializers.put(Object.class, new JacksonJsonSerializer<>());
        deadLetterProducers = new DefaultKafkaProducerFactory<>(properties.buildProducerProperties(),
                new StringSerializer(), new DelegatingByTypeSerializer(serializers, true));
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(new KafkaTemplate<>(deadLetterProducers),
                (record, e) -> {
                    log.error("event moved to {}{}: partition={}, offset={}", record.topic(), DEAD_LETTER_SUFFIX,
                            record.partition(), record.offset(), e);
                    meters.counter("events.dead.lettered", "topic", record.topic()).increment();
                    return new TopicPartition(record.topic() + DEAD_LETTER_SUFFIX, record.partition());
                });
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(6);
        backOff.setInitialInterval(500);
        backOff.setMultiplier(2);
        backOff.setMaxInterval(10_000);
        return new DefaultErrorHandler(recoverer, backOff);
    }

    @Override
    public void destroy() {
        if (deadLetterProducers != null) {
            deadLetterProducers.destroy();
        }
    }
}
