package com.cityissues.dashboard.consumer;

import com.cityissues.dashboard.model.ReportView;
import com.cityissues.dashboard.model.ReportViewRepository;
import com.cityissues.events.CityEvent;
import com.cityissues.events.CrewAssigned;
import com.cityissues.events.ReportCreated;
import com.cityissues.events.ReportDeleted;
import com.cityissues.events.ReportStatusChanged;
import com.cityissues.events.ReportsMerged;
import com.cityissues.events.Topics;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.AbstractConsumerSeekAware;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;
import java.util.function.Consumer;

/**
 * Builds the read copy from the topic. On startup it always seeks to the first event, so the
 * in-memory DB is rebuilt from scratch. Every update is safe to apply twice; unreadable
 * messages and events for unknown reports are logged and skipped.
 */
@Component
class EventConsumer extends AbstractConsumerSeekAware {
    private static final Logger log = LoggerFactory.getLogger(EventConsumer.class);

    private final ReportViewRepository reports;
    private final ReplayStatus status;
    private final JsonMapper json;
    private volatile boolean replayed;

    EventConsumer(ReportViewRepository reports, ReplayStatus status, JsonMapper json) {
        this.reports = reports;
        this.status = status;
        this.json = json;
    }

    @Override
    public void onPartitionsAssigned(Map<TopicPartition, Long> assignments, ConsumerSeekCallback callback) {
        super.onPartitionsAssigned(assignments, callback);
        if (!replayed) {
            callback.seekToBeginning(assignments.keySet());
            replayed = true;
            log.info("Replaying {} from the beginning", assignments.keySet());
        }
    }

    @KafkaListener(topics = Topics.CITY_REPORTS)
    @Transactional
    void onMessage(ConsumerRecord<String, String> record) {
        CityEvent event;
        try {
            event = json.readValue(record.value(), CityEvent.class);
        } catch (RuntimeException e) {
            log.warn("Skipping unreadable message at offset {}: {}", record.offset(), e.getMessage());
            status.skipped(record.offset());
            return;
        }
        boolean applied = switch (event) {
            case ReportCreated e -> {
                if (!reports.existsById(e.reportId())) {
                    reports.save(ReportView.from(e));
                }
                yield true;
            }
            case CrewAssigned e -> update(e.reportId(), r -> r.assign(e.crew(), e.priority(), e.severity()));
            case ReportsMerged e -> e.mergedReportIds().stream()
                    .map(id -> update(id, r -> r.mergeInto(e.reportId())))
                    .reduce(true, Boolean::logicalAnd);
            case ReportStatusChanged e -> update(e.reportId(), r -> r.setStatus(e.newStatus()));
            case ReportDeleted e -> remove(e.reportId());
        };
        if (applied) {
            status.applied(record.offset(), event.occurredAt());
        } else {
            status.skipped(record.offset());
        }
    }

    private boolean remove(long reportId) {
        if (!reports.existsById(reportId)) {
            log.warn("Delete for unknown report {} ignored", reportId);
            return false;
        }
        reports.deleteById(reportId);
        return true;
    }

    private boolean update(long reportId, Consumer<ReportView> change) {
        return reports.findById(reportId).map(r -> {
            change.accept(r);
            return true;
        }).orElseGet(() -> {
            log.warn("Event for unknown report {} ignored", reportId);
            return false;
        });
    }
}
