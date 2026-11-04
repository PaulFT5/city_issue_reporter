package com.cityissues.report.report;

/** The app covers Timișoara only: pins must fall inside this box (the city plus a small margin). */
public final class Timisoara {
    static final double MIN_LAT = 45.69, MAX_LAT = 45.81;
    static final double MIN_LON = 21.13, MAX_LON = 21.33;

    private Timisoara() {
    }

    public static boolean contains(double lat, double lon) {
        return lat >= MIN_LAT && lat <= MAX_LAT && lon >= MIN_LON && lon <= MAX_LON;
    }
}
