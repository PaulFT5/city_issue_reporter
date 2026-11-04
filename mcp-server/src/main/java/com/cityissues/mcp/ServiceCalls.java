package com.cityissues.mcp;

import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.function.Supplier;

/** Wraps every REST call so failures reach the model as short, actionable messages. */
@Component
class ServiceCalls {

    private final JsonMapper json = JsonMapper.builder().build();

    <T> T call(String service, Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException e) {
            int code = e.getStatusCode().value();
            String hint = switch (code) {
                case 404 -> "That id does not exist; use only ids from list_new_reports or other tool results.";
                case 409 -> "Do not retry this call; continue with the next report.";
                default -> "Fix the arguments or skip this report.";
            };
            throw new ToolException(service + " refused (" + code + "): " + detail(e) + ". " + hint);
        } catch (ResourceAccessException e) {
            throw new ToolException(service + " is unreachable. Stop and say that triage could not complete.");
        }
    }

    /** The ProblemDetail "detail" field, or the raw body. */
    private String detail(RestClientResponseException e) {
        String body = e.getResponseBodyAsString();
        try {
            JsonNode node = json.readTree(body);
            if (node.hasNonNull("detail")) {
                return node.get("detail").asString();
            }
        } catch (RuntimeException ignored) {
            // not JSON
        }
        return body.isBlank() ? e.getStatusText() : body;
    }
}
