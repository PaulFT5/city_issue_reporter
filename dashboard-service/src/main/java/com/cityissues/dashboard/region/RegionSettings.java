package com.cityissues.dashboard.region;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Which simulated region this copy runs in and how far away it is. All copies run on one machine,
 * so "distance" is an artificial delay added to every API response; it can be changed at runtime
 * to simulate the user moving.
 */
@Component
public class RegionSettings {

    public static final int MAX_DELAY_MS = 5000;

    private final String region;
    private final AtomicInteger delayMs;

    RegionSettings(@Value("${region.name:local}") String region,
                   @Value("${region.delay-ms:0}") int delayMs) {
        this.region = region;
        this.delayMs = new AtomicInteger(clamp(delayMs));
    }

    public String region() {
        return region;
    }

    public int delayMs() {
        return delayMs.get();
    }

    public void setDelayMs(int ms) {
        delayMs.set(clamp(ms));
    }

    private static int clamp(int ms) {
        return Math.max(0, Math.min(MAX_DELAY_MS, ms));
    }
}
