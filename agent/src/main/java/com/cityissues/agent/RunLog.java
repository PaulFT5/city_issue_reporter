package com.cityissues.agent;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/** The last few runs, in memory (enough for a demo; lost on restart). */
@Component
class RunLog {

    private static final int KEEP = 10;
    private final Deque<TriageRun> runs = new ArrayDeque<>();

    synchronized void add(TriageRun run) {
        runs.addFirst(run);
        while (runs.size() > KEEP) runs.removeLast();
    }

    synchronized Optional<TriageRun> latest() {
        return Optional.ofNullable(runs.peekFirst());
    }

    synchronized List<TriageRun> all() {
        return List.copyOf(runs);
    }
}
