package com.cityissues.events;

public enum IssueType {
    ROAD_HAZARD(Crew.ROADS),
    PEDESTRIAN_HAZARD(Crew.ROADS),
    LIGHTING(Crew.LIGHTING),
    WASTE_CLEANLINESS(Crew.SANITATION),
    OTHER(null);

    private final Crew defaultCrew;

    IssueType(Crew defaultCrew) {
        this.defaultCrew = defaultCrew;
    }

    /** The crew that usually handles this type; null for OTHER. */
    public Crew defaultCrew() {
        return defaultCrew;
    }
}
