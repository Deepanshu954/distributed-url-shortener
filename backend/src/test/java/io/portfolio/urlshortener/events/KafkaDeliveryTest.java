package io.portfolio.urlshortener.events;

import io.portfolio.urlshortener.analytics.service.AnalyticsService;
import io.portfolio.urlshortener.contracts.ClickEvent;
import io.portfolio.urlshortener.contracts.EventPublisher;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The real Kafka path: publisher, broker (in this process), consumers, dead-letter topic. */
@SpringBootTest(properties = {"app.kafka.enabled=true", "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}"})
@EmbeddedKafka(kraft = true, brokerProperties = "auto.create.topics.enable=false")
@DirtiesContext
class KafkaDeliveryTest {

    @Autowired
    private EmbeddedKafkaBroker broker;
    @Autowired
    private EventPublisher publisher;
    @Autowired
    private AnalyticsService stats;

    @Test
    void aMessageThatIsNotJsonIsSetAsideAndTheNextOnesAreCounted() throws Exception {
        String code = "k" + UUID.randomUUID().toString().substring(0, 12);
        publisher.publishClick(ClickEvent.of(code, null, null, "r"));
        try (KafkaProducer<String, String> raw = new KafkaProducer<>(
                Map.of("bootstrap.servers", broker.getBrokersAsString()), new StringSerializer(), new StringSerializer())) {
            raw.send(new ProducerRecord<>(KafkaConfig.CLICKS, code, "not json")).get(); // same key: same partition
        }
        for (int i = 0; i < 5; i++) {
            publisher.publishClick(ClickEvent.of(code, null, null, "r"));
        }

        Awaitility.await().atMost(Duration.ofSeconds(30))
                .untilAsserted(() -> assertThat(stats.getStats(code).clickCount()).isEqualTo(6));

        try (Consumer<String, String> deadLetters = new DefaultKafkaConsumerFactory<>(
                KafkaTestUtils.consumerProps("dead-letters", "true", broker), new StringDeserializer(), new StringDeserializer()).createConsumer()) {
            deadLetters.subscribe(java.util.List.of(KafkaConfig.CLICKS + KafkaConfig.DEAD_LETTER_SUFFIX));
            ConsumerRecord<String, String> moved = KafkaTestUtils.getSingleRecord(
                    deadLetters, KafkaConfig.CLICKS + KafkaConfig.DEAD_LETTER_SUFFIX, Duration.ofSeconds(10));
            assertThat(moved.key()).isEqualTo(code);
            assertThat(moved.value()).isEqualTo("not json");
        }
    }
}
