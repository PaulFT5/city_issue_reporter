package com.cityissues.report.kafka;

import com.cityissues.events.CityEvent;
import com.cityissues.events.Topics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Services publish {@link CityEvent}s as Spring application events inside their transaction;
 * they are sent to Kafka only after the transaction commits.
 */
@Component
class EventPublisher {
    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    EventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    @TransactionalEventListener
    void afterCommit(CityEvent event) {
        String payload = json.writerFor(CityEvent.class).writeValueAsString(event);
        kafka.send(Topics.CITY_REPORTS, String.valueOf(event.reportId()), payload)
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.error("Event {} for report {} was not sent", event.getClass().getSimpleName(),
                                event.reportId(), error);
                    }
                });
    }
}
