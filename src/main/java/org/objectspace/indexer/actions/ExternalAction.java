package org.objectspace.indexer.actions;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.objectspace.indexer.core.Action;
import org.objectspace.indexer.core.ActionCapability;
import org.objectspace.indexer.model.ResultV2;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Invokes external REST HTTP endpoints or webhook services to perform custom metadata extraction.
 * <p>
 * Supports both parameterized GET requests (with path placeholders like {@code [[PATH]]}) and JSON POST
 * requests with structured JSON request bodies. Merges resulting {@link ResultV2} payloads or records
 * raw HTTP responses into the metadata map.
 * </p>
 */
public class ExternalAction implements Action {

    private static final Logger log = LoggerFactory.getLogger(ExternalAction.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    /**
     * Webhook HTTP invocation method.
     */
    public enum CallType {
        /** HTTP GET request with path parameter substitution. */
        EACTURL,
        /** HTTP POST request with JSON payload. */
        EACTJSONPOST;

        /**
         * Resolves the CallType enum constant from a string identifier.
         *
         * @param name string name (e.g. "EACTURL", "EACTJSONPOST", "JSONPOST")
         * @return matching CallType (defaults to EACTURL)
         */
        public static CallType fromString(String name) {
            if (name == null || name.isBlank()) return EACTURL;
            return switch (name.trim().toUpperCase(Locale.ROOT)) {
                case "EACTJSONPOST", "JSONPOST" -> EACTJSONPOST;
                default -> EACTURL;
            };
        }
    }

    private final String name;
    private final String url;
    private final CallType callType;
    private final Pattern mimePattern;
    private final Set<ActionCapability> capabilities;
    private final Duration timeout;
    private final HttpClient httpClient;
    private final int weight;

    /**
     * Constructs an ExternalAction with default timeout (15s) and priority weight (100).
     *
     * @param name         action identifier name
     * @param url          target webhook URL
     * @param callType     HTTP method invocation type (GET url or POST json)
     * @param mimePattern  optional MIME type filter pattern
     * @param capabilities supported ActionCapability set
     */
    public ExternalAction(String name, String url, CallType callType, String mimePattern, Set<ActionCapability> capabilities) {
        this(name, url, callType, mimePattern, capabilities, Duration.ofSeconds(15), 100);
    }

    /**
     * Constructs an ExternalAction with custom timeout and priority weight.
     *
     * @param name         action identifier name
     * @param url          target webhook URL
     * @param callType     HTTP method invocation type
     * @param mimePattern  optional MIME type filter pattern
     * @param capabilities supported ActionCapability set
     * @param timeout      HTTP connect and request timeout duration
     * @param weight       execution priority weight
     */
    public ExternalAction(String name, String url, CallType callType, String mimePattern, Set<ActionCapability> capabilities, Duration timeout, int weight) {
        this.name = (name != null && !name.isBlank()) ? name : "external";
        this.url = (url != null) ? url : "";
        this.callType = (callType != null) ? callType : CallType.EACTURL;
        this.mimePattern = (mimePattern != null && !mimePattern.isBlank()) ? Pattern.compile(mimePattern) : null;
        this.capabilities = (capabilities != null && !capabilities.isEmpty()) ? capabilities : Set.of(ActionCapability.ACTFILE);
        this.timeout = (timeout != null) ? timeout : Duration.ofSeconds(15);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(this.timeout)
                .build();
        this.weight = weight;
    }

    @Override
    public ResultV2 stream(InputStream input, String filename, String contentType) throws Exception {
        return executeWebhook(filename, contentType);
    }

    @Override
    public ResultV2 doV2(Path path) throws Exception {
        return executeWebhook(path.toAbsolutePath().toString(), null);
    }

    private ResultV2 executeWebhook(String pathOrFilename, String contentType) {
        ResultV2 result = ResultV2.empty();
        try {
            HttpRequest request;
            if (callType == CallType.EACTURL) {
                String targetUrl = url.replace("[[PATH]]", URLEncoder.encode(pathOrFilename != null ? pathOrFilename : "", StandardCharsets.UTF_8));
                request = HttpRequest.newBuilder()
                        .uri(URI.create(targetUrl))
                        .timeout(timeout)
                        .GET()
                        .build();
            } else {
                Map<String, String> body = Map.of("path", pathOrFilename != null ? pathOrFilename : "", "contentType", contentType != null ? contentType : "");
                String jsonBody = OBJECT_MAPPER.writeValueAsString(body);
                request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .timeout(timeout)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                        .build();
            }

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300 && response.body() != null && !response.body().isBlank()) {
                try {
                    ResultV2 webhookResult = OBJECT_MAPPER.readValue(response.body(), ResultV2.class);
                    result.merge(webhookResult);
                } catch (Exception e) {
                    result.setMetadata(getName(), Map.of("status", response.statusCode(), "body", response.body()));
                }
            } else {
                result.addError(getName(), "HTTP status " + response.statusCode());
            }
        } catch (Exception e) {
            log.debug("External action webhook {} error: {}", getName(), e.getMessage());
            result.addError(getName(), "Webhook error: " + e.getMessage());
        }
        return result;
    }

    @Override
    public boolean canHandle(String contentType, String filename) {
        if (contentType != null && mimePattern != null) {
            return mimePattern.matcher(contentType).find();
        }
        return true;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public Set<ActionCapability> getCaps() {
        return Collections.unmodifiableSet(capabilities);
    }

    @Override
    public int getWeight() {
        return weight;
    }
}
