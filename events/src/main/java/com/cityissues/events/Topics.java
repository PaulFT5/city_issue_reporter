package com.cityissues.events;

public final class Topics {
    /** Single topic, keyed by report id, unlimited retention (the dashboard replays it). */
    public static final String CITY_REPORTS = "city-reports";

    private Topics() {
    }
}
