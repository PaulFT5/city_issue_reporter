package com.cityissues.events;

/** NEW -> ASSIGNED -> FIXED, or NEW/ASSIGNED -> MERGED (into another report). */
public enum ReportStatus {
    NEW, ASSIGNED, FIXED, MERGED
}
