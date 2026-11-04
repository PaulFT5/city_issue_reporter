package com.cityissues.events;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

import java.time.Instant;
import java.util.UUID;

/** Base of every event on the topic. The Kafka key is {@link #reportId()}. */
@JsonTypeInfo(use = JsonTypeInfo.Id.NAME, property = "type")
@JsonSubTypes({
        @JsonSubTypes.Type(value = ReportCreated.class, name = "ReportCreated"),
        @JsonSubTypes.Type(value = ReportStatusChanged.class, name = "ReportStatusChanged"),
        @JsonSubTypes.Type(value = ReportsMerged.class, name = "ReportsMerged"),
        @JsonSubTypes.Type(value = CrewAssigned.class, name = "CrewAssigned"),
        @JsonSubTypes.Type(value = ReportDeleted.class, name = "ReportDeleted")
})
public sealed interface CityEvent permits ReportCreated, ReportStatusChanged, ReportsMerged, CrewAssigned, ReportDeleted {
    UUID eventId();

    Instant occurredAt();

    long reportId();
}
