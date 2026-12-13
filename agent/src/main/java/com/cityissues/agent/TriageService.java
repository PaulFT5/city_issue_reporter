package com.cityissues.agent;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.mcp.SyncMcpToolCallbackProvider;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Runs triage: fetch the reports that need it through MCP, then let Gemini propose merges and dispatches
 * with the MCP tools. One run at a time; the "Triage now" button and the morning schedule share this code.
 */
@Service
class TriageService {

    private static final Logger log = LoggerFactory.getLogger(TriageService.class);
    private static final String NO_KEY = "not-set";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final ChatClient chat;
    private final List<McpSyncClient> mcp;
    private final RunLog runs;
    private final String systemPrompt;
    private final String apiKey;
    private final Duration timeout;
    private final Duration firstResponseTimeout;
    private final int maxToolCalls;
    private final String modelName;
    private final String fallbackModels;
    private static final int MAX_ATTEMPTS = 3;

    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService runner = Executors.newSingleThreadExecutor(r -> new Thread(r, "triage-run"));
    private final ExecutorService modelPool = Executors.newCachedThreadPool(r -> new Thread(r, "triage-model"));

    TriageService(ChatClient.Builder chat, List<McpSyncClient> mcp, RunLog runs,
                  @Value("classpath:prompts/triage-system.st") Resource prompt,
                  @Value("${spring.ai.google.genai.api-key:" + NO_KEY + "}") String apiKey,
                  @Value("${triage.timeout:180s}") Duration timeout,
                  @Value("${triage.first-response-timeout:60s}") Duration firstResponseTimeout,
                  @Value("${triage.max-tool-calls:120}") int maxToolCalls,
                  @Value("${spring.ai.google.genai.chat.options.model:}") String modelName,
                  @Value("${triage.fallback-models:}") String fallbackModels) throws IOException {
        this.chat = chat.build();
        this.mcp = mcp;
        this.runs = runs;
        this.systemPrompt = prompt.getContentAsString(StandardCharsets.UTF_8);
        this.apiKey = apiKey;
        this.timeout = timeout;
        this.firstResponseTimeout = firstResponseTimeout;
        this.maxToolCalls = maxToolCalls;
        this.modelName = modelName;
        this.fallbackModels = fallbackModels;
    }

    /** Starts a run in the background and returns it right away (the web app polls for the result). */
    TriageRun start(TriageRun.Trigger trigger) {
        if (apiKey == null || apiKey.isBlank() || NO_KEY.equals(apiKey)) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "GEMINI_API_KEY is not set. Add it to .env and run: docker compose up -d agent");
        }
        if (!running.compareAndSet(false, true)) {
            long active = runs.latest().map(TriageRun::getId).orElse(0L);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A triage run is already in progress (#" + active + ")");
        }
        TriageRun run = new TriageRun(trigger);
        runs.add(run);
        runner.submit(() -> {
            try {
                executeWithRetry(run);
            } catch (Exception e) {
                log.warn("Triage run #{} failed", run.getId(), e);
                run.fail(friendly(e));
            } finally {
                running.set(false);
            }
        });
        return run;
    }

    /**
     * Gemini's free tier often answers "busy" (503) or "rate limited" (429) for a moment. Retry the whole run a few
     * times with a pause; each attempt re-fetches the reports, so proposals made before the failure are not repeated.
     */
    private void executeWithRetry(TriageRun run) throws Exception {
        List<String> models = new ArrayList<>();
        models.add(modelName);
        for (String m : fallbackModels.split(",")) {
            if (!m.isBlank() && !models.contains(m.strip())) models.add(m.strip());
        }
        long deadline = System.nanoTime() + timeout.toNanos(); // one time budget for the whole run, all attempts
        for (int attempt = 0; ; attempt++) {
            String model = models.get(attempt % models.size());
            try {
                run.model(model);
                execute(run, model, deadline);
                return;
            } catch (Exception e) {
                boolean timeLeft = deadline - System.nanoTime() > TimeUnit.SECONDS.toNanos(10);
                if (attempt >= MAX_ATTEMPTS - 1 || !retryable(e) || !timeLeft) throw e;
                String next = models.get((attempt + 1) % models.size());
                run.step("retry", "{}", false, model + " busy (" + rootMessage(e).strip() + "); trying " + next);
                log.info("Triage run #{}: {} busy, retrying with {}", run.getId(), model, next);
                Thread.sleep(2000);
            }
        }
    }

    private static boolean retryable(Throwable e) {
        String msg = rootMessage(e);
        return e instanceof ModelSilentException
                || msg.contains("503") || msg.contains("429") || msg.contains("UNAVAILABLE")
                || msg.contains("RESOURCE_EXHAUSTED") || msg.toLowerCase().contains("high demand");
    }

    private static String rootMessage(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        return String.valueOf(root.getMessage());
    }

    /** Every morning, same rules as the button. */
    @Scheduled(cron = "${triage.cron}", zone = "${triage.zone}")
    void morning() {
        try {
            TriageRun run = start(TriageRun.Trigger.SCHEDULED);
            log.info("Morning triage started (#{})", run.getId());
        } catch (ResponseStatusException e) {
            log.warn("Morning triage skipped: {}", e.getReason());
        }
    }

    /** The model sent nothing back (no tool call, no answer) in time: a hang, treated like "busy". */
    static class ModelSilentException extends Exception {
        ModelSilentException(String message) { super(message); }
    }

    private void execute(TriageRun run, String model, long deadline) throws Exception {
        // 1. Pre-fetch without the LLM: saves model requests, and an empty queue costs nothing.
        String reports = callTool("list_new_reports", Map.of());
        int count = countReports(reports);
        run.considered(count);
        run.step("list_new_reports", "{}", true, count + " report(s) need triage");
        if (count == 0) {
            run.succeed("Nothing to triage: every new report already has a proposal.");
            return;
        }
        String crews = callTool("get_crew_load", Map.of());
        run.step("get_crew_load", "{}", true, crews);

        // 2. One model conversation; the model calls the propose tools itself.
        AtomicInteger calls = new AtomicInteger();
        AtomicBoolean stopped = new AtomicBoolean();
        List<ToolCallback> tools = SyncMcpToolCallbackProvider.syncToolCallbacks(mcp).stream()
                .map(t -> (ToolCallback) new RecordingToolCallback(t, run, calls, maxToolCalls, stopped))
                .toList();
        String user = """
                New reports that need triage (JSON):
                %s

                Current crew load (JSON):
                %s
                """.formatted(reports, crews);
        Future<String> answer = modelPool.submit(() -> chat.prompt()
                .options(GoogleGenAiChatOptions.builder().model(model).temperature(0.2))
                .system(systemPrompt).user(user).toolCallbacks(tools).call().content());
        try {
            // A hung model never errors, so give it a short window to make its first move, then fall back.
            long firstWait = Math.min(firstResponseTimeout.toNanos(), deadline - System.nanoTime());
            try {
                run.succeed(answer.get(Math.max(firstWait, 0), TimeUnit.NANOSECONDS));
                return;
            } catch (TimeoutException e) {
                if (calls.get() == 0) {
                    throw new ModelSilentException("no response in " + firstResponseTimeout.toSeconds() + " s");
                }
            }
            run.succeed(answer.get(Math.max(deadline - System.nanoTime(), 0), TimeUnit.NANOSECONDS));
        } catch (TimeoutException e) {
            run.fail("Triage took longer than " + timeout.toSeconds() + " s and was stopped. "
                    + "Proposals made so far are kept.");
        } finally {
            stopped.set(true);     // a late answer from this attempt cannot call tools any more
            answer.cancel(true);   // interrupts the model thread
        }
    }

    private String callTool(String name, Map<String, Object> args) {
        McpSchema.CallToolResult result = mcp.getFirst().callTool(new McpSchema.CallToolRequest(name, args));
        String text = result.content().stream()
                .filter(McpSchema.TextContent.class::isInstance)
                .map(c -> ((McpSchema.TextContent) c).text())
                .collect(Collectors.joining());
        if (Boolean.TRUE.equals(result.isError())) {
            throw new IllegalStateException(name + " failed: " + text);
        }
        return text;
    }

    /** list_new_reports returns a JSON array, one element per report. */
    private int countReports(String json) {
        return json.isBlank() ? 0 : JSON.readTree(json).size();
    }

    /** Tool names may carry a client prefix; show the plain MCP name. */
    static String shortName(String name) {
        for (String t : List.of("list_new_reports", "find_nearby_reports", "get_report", "get_crew_load",
                "propose_merge", "propose_dispatch")) {
            if (name.endsWith(t)) return t;
        }
        return name;
    }

    private String friendly(Throwable e) {
        if (e instanceof ModelSilentException) {
            return "Gemini did not respond (" + e.getMessage() + ") on any of the models tried. Try again in a minute.";
        }
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        String msg = String.valueOf(root.getMessage());
        if (msg.contains("429") || msg.contains("RESOURCE_EXHAUSTED") || msg.toLowerCase().contains("quota")) {
            return "Gemini rate limit reached. Wait a minute and try again, or set a lighter GEMINI_MODEL in .env.";
        }
        if (msg.contains("API key") || msg.contains("API_KEY") || msg.contains("401") || msg.contains("403")) {
            return "Gemini rejected the API key. Check GEMINI_API_KEY in .env.";
        }
        if (msg.contains("503") || msg.contains("UNAVAILABLE") || msg.toLowerCase().contains("high demand")) {
            return "Gemini is busy right now (tried " + MAX_ATTEMPTS + " times across the fallback models). Try again in a minute.";
        }
        if (msg.contains("404") && msg.toLowerCase().contains("model")) {
            return "Gemini model '" + modelName + "' is not available. Set GEMINI_MODEL in .env (" + msg.strip() + ")";
        }
        return msg.strip();
    }

    @EventListener(ApplicationReadyEvent.class)
    void logTools() {
        try {
            String names = SyncMcpToolCallbackProvider.syncToolCallbacks(mcp).stream()
                    .map(t -> t.getToolDefinition().name()).collect(Collectors.joining(", "));
            log.info("MCP tools available to the agent: {}", names);
        } catch (RuntimeException e) {
            log.warn("Could not list MCP tools at startup: {}", e.getMessage());
        }
    }
}
