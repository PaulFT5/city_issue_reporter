package com.cityissues.agent;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

/** One triage run: what triggered it, every tool call the model made, and the outcome. */
public class TriageRun {

    public enum Trigger { MANUAL, SCHEDULED }

    public enum Status { RUNNING, SUCCEEDED, FAILED }

    /** One tool call, shortened for display. */
    public record Step(Instant at, String tool, String args, boolean ok, String result) {
    }

    private static final AtomicLong IDS = new AtomicLong();

    private final long id = IDS.incrementAndGet();
    private final Trigger trigger;
    private final Instant startedAt = Instant.now();
    private volatile Status status = Status.RUNNING;
    private volatile Instant finishedAt;
    private volatile int reportsConsidered;
    private final List<Long> proposalIds = new ArrayList<>();
    private int merges;
    private int dispatches;
    private final List<Step> steps = new ArrayList<>();
    private volatile String summary;
    private volatile String error;
    private volatile String model;

    TriageRun(Trigger trigger) {
        this.trigger = trigger;
    }

    synchronized void step(String tool, String args, boolean ok, String result) {
        steps.add(new Step(Instant.now(), tool, shorten(args), ok, shorten(result)));
    }

    synchronized void proposal(long proposalId, boolean merge) {
        proposalIds.add(proposalId);
        if (merge) merges++; else dispatches++;
    }

    void model(String model) {
        this.model = model;
    }

    void considered(int count) {
        this.reportsConsidered = count;
    }

    void succeed(String summary) {
        this.summary = summary;
        this.status = Status.SUCCEEDED;
        this.finishedAt = Instant.now();
    }

    void fail(String error) {
        this.error = error;
        this.status = Status.FAILED;
        this.finishedAt = Instant.now();
    }

    private static String shorten(String s) {
        return s == null || s.length() <= 300 ? s : s.substring(0, 297) + "...";
    }

    public long getId() { return id; }
    public Trigger getTrigger() { return trigger; }
    public Status getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public Long getDurationSeconds() {
        return finishedAt == null ? null : Duration.between(startedAt, finishedAt).toSeconds();
    }
    public int getReportsConsidered() { return reportsConsidered; }
    public synchronized List<Long> getProposalIds() { return List.copyOf(proposalIds); }
    public synchronized int getMerges() { return merges; }
    public synchronized int getDispatches() { return dispatches; }
    public synchronized List<Step> getSteps() { return List.copyOf(steps); }
    public String getSummary() { return summary; }
    public String getError() { return error; }
    public String getModel() { return model; }
}
