package com.cityissues.agent;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wraps an MCP tool for one run: records every call in the run log, counts the proposals it creates,
 * and stops the model after a fixed number of calls so a confused model cannot loop forever.
 */
class RecordingToolCallback implements ToolCallback {

    /** Matches "proposalId":12 in the tool result, whether or not the JSON is escaped inside a text field. */
    private static final Pattern PROPOSAL_ID = Pattern.compile("proposalId\\\\?\"\\s*:\\s*(\\d+)");

    private final ToolCallback delegate;
    private final TriageRun run;
    private final AtomicInteger calls;
    private final int budget;
    private final AtomicBoolean stopped;

    RecordingToolCallback(ToolCallback delegate, TriageRun run, AtomicInteger calls, int budget, AtomicBoolean stopped) {
        this.delegate = delegate;
        this.run = run;
        this.calls = calls;
        this.budget = budget;
        this.stopped = stopped;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return delegate.getToolDefinition();
    }

    @Override
    public ToolMetadata getToolMetadata() {
        return delegate.getToolMetadata();
    }

    @Override
    public String call(String input) {
        return call(input, null);
    }

    @Override
    public String call(String input, ToolContext context) {
        String tool = TriageService.shortName(getToolDefinition().name());
        if (stopped.get()) {
            // The run timed out or moved to another model: a late answer from this attempt must not act any more.
            throw new IllegalStateException("Triage attempt was stopped; tool call ignored.");
        }
        if (calls.incrementAndGet() > budget) {
            String stop = "Tool budget exhausted. Stop calling tools and write your summary now.";
            run.step(tool, input, false, stop);
            return stop;
        }
        try {
            String result = context == null ? delegate.call(input) : delegate.call(input, context);
            boolean ok = !result.contains("\"isError\":true") && !result.contains("refused (") && !result.contains("must be one of");
            run.step(tool, input, ok, result);
            if (ok && tool.startsWith("propose_")) {
                Matcher m = PROPOSAL_ID.matcher(result);
                if (m.find()) run.proposal(Long.parseLong(m.group(1)), tool.equals("propose_merge"));
            }
            return result;
        } catch (RuntimeException e) {
            run.step(tool, input, false, e.getMessage());
            throw e;
        }
    }
}
